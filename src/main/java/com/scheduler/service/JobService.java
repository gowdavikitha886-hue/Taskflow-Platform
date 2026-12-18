package com.scheduler.service;

import com.scheduler.model.Job;
import com.scheduler.model.JobDependency;
import com.scheduler.model.JobExecution;
import com.scheduler.repository.ExecutionRepository;
import com.scheduler.repository.JobDependencyRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.util.CronUtils;
import com.scheduler.util.JobStatus;
import org.quartz.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class JobService {
    private static final Logger log = LoggerFactory.getLogger(JobService.class);
    private final JobRepository jobRepository;
    private final JobDependencyRepository dependencyRepository;
    private final ExecutionRepository executionRepository;
    private final ExecutionService executionService;
    private final Scheduler scheduler;
    private final NotificationService notificationService;

    public JobService(JobRepository jobRepository, JobDependencyRepository dependencyRepository,
                      ExecutionRepository executionRepository, ExecutionService executionService,
                      Scheduler scheduler, NotificationService notificationService) {
        this.jobRepository = jobRepository;
        this.dependencyRepository = dependencyRepository;
        this.executionRepository = executionRepository;
        this.executionService = executionService;
        this.scheduler = scheduler;
        this.notificationService = notificationService;
    }

    public List<Job> findAll() { return jobRepository.findAllWithCreator(); }
    public Optional<Job> findById(Long id) { return jobRepository.findById(id); }
    public List<Job> findRecent() { return jobRepository.findTop5ByOrderByCreatedAtDesc(); }

    @Transactional
    public Job save(Job job) {
        job.setCronExpression(job.getCronExpression().trim());
        job.setNextExecutionTime(CronUtils.nextExecution(job.getCronExpression()));
        if (!job.isEnabled()) job.setStatus(JobStatus.DISABLED);
        else if (job.getStatus() == null || job.getStatus() == JobStatus.DISABLED) job.setStatus(JobStatus.SCHEDULED);
        Job saved = jobRepository.save(job);
        syncSchedule(saved);
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Job job = jobRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Job not found"));
        // remove dependencies where this job participates
        dependencyRepository.deleteAll(dependencyRepository.findByJobId(id));
        dependencyRepository.deleteAll(dependencyRepository.findByDependsOnId(id));
        unschedule(job);
        jobRepository.delete(job);
    }

    public void syncSchedule(Job job) {
        try {
            JobKey key = jobKey(job.getId());
            if (!job.isEnabled() || job.getStatus() == JobStatus.PAUSED || job.getStatus() == JobStatus.DISABLED) {
                if (scheduler.checkExists(key)) scheduler.pauseJob(key);
                return;
            }
            JobDetail detail = JobBuilder.newJob(QuartzJobRunner.class)
                    .withIdentity(key)
                    .usingJobData("jobId", job.getId())
                    .storeDurably()
                    .build();
            String cron = CronUtils.normalize(job.getCronExpression());
            CronTrigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(triggerKey(job.getId()))
                    .forJob(detail)
                    .withSchedule(CronScheduleBuilder.cronSchedule(cron).withMisfireHandlingInstructionFireAndProceed())
                    .build();
            if (scheduler.checkExists(key)) {
                scheduler.addJob(detail, true);
                scheduler.rescheduleJob(triggerKey(job.getId()), trigger);
            } else {
                scheduler.scheduleJob(detail, trigger);
            }
            if (scheduler.checkExists(key)) scheduler.resumeJob(key);
        } catch (Exception e) {
            log.error("Failed to schedule job {}: {}", job.getId(), e.getMessage());
            throw new IllegalArgumentException("Scheduling failed: " + e.getMessage());
        }
    }

    public void unschedule(Job job) {
        try { scheduler.deleteJob(jobKey(job.getId())); } catch (Exception e) { log.warn("Unschedule failed: {}", e.getMessage()); }
    }

    public void pauseJob(Long id) {
        Job job = jobRepository.findById(id).orElseThrow();
        job.setStatus(JobStatus.PAUSED);
        job.setEnabled(false);
        jobRepository.save(job);
        try { scheduler.pauseJob(jobKey(id)); } catch (Exception e) { log.warn("Pause failed: {}", e.getMessage()); }
    }

    public void resumeJob(Long id) {
        Job job = jobRepository.findById(id).orElseThrow();
        job.setStatus(JobStatus.SCHEDULED);
        job.setEnabled(true);
        job.setNextExecutionTime(CronUtils.nextExecution(job.getCronExpression()));
        jobRepository.save(job);
        syncSchedule(job);
    }

    public void runNow(Long id, String executor) {
        Job job = jobRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Job not found"));
        if (!dependenciesSatisfied(job)) {
            throw new IllegalStateException("Cannot run job: required dependencies have not completed successfully.");
        }
        executionService.runJobAsync(job.getId(), executor);
    }

    public void triggerScheduledExecution(Long jobId) {
        jobRepository.findById(jobId).ifPresent(job -> {
            // refresh next execution time
            job.setNextExecutionTime(CronUtils.nextExecution(job.getCronExpression()));
            jobRepository.save(job);
            if (!job.isEnabled() || job.getStatus() == JobStatus.PAUSED) return;
            if (job.getStatus() == JobStatus.RUNNING) {
                log.info("Skipping scheduled run for job {} because it is already running", jobId);
                return;
            }
            if (!dependenciesSatisfied(job)) {
                log.warn("Skipping job {} - dependencies not satisfied", jobId);
                notificationService.notify(job.getCreatedBy() != null ? job.getCreatedBy().getEmail() : "system",
                        "Job skipped: " + job.getName(), "Scheduled run skipped because dependencies were not satisfied.", "WARNING", job);
                return;
            }
            // priority: simple policy - if many running, still allow queue via executor; high priority note logged
            log.info("Triggering scheduled job {} with priority {}", jobId, job.getPriority());
            executionService.runJob(job, "SCHEDULER", 1);
        });
    }

    public boolean dependenciesSatisfied(Job job) {
        List<JobDependency> deps = dependencyRepository.findByJobId(job.getId());
        for (JobDependency dep : deps) {
            if (!dep.isRequired()) continue;
            List<JobExecution> execs = executionRepository.findByJobIdOrderByStartedAtDesc(dep.getDependsOn().getId());
            boolean ok = execs.stream().anyMatch(e -> e.getStatus() == JobStatus.COMPLETED);
            if (!ok) return false;
        }
        return true;
    }

    public String validateDependency(Long jobId, Long dependsOnId) {
        if (jobId.equals(dependsOnId)) return "A job cannot depend on itself.";
        if (dependencyRepository.existsByJobIdAndDependsOnId(jobId, dependsOnId)) return "Dependency already exists.";
        // cycle check: does dependsOn eventually depend on jobId?
        if (createsCycle(jobId, dependsOnId)) return "Circular dependency detected.";
        return null;
    }

    private boolean createsCycle(Long jobId, Long dependsOnId) {
        // if walking from dependsOn via its dependencies reaches jobId => cycle
        java.util.Set<Long> visited = new java.util.HashSet<>();
        java.util.ArrayDeque<Long> stack = new java.util.ArrayDeque<>();
        stack.push(dependsOnId);
        while (!stack.isEmpty()) {
            Long cur = stack.pop();
            if (!visited.add(cur)) continue;
            if (cur.equals(jobId)) return true;
            for (JobDependency d : dependencyRepository.findByJobId(cur)) {
                if (d.getDependsOn() != null) stack.push(d.getDependsOn().getId());
            }
        }
        return false;
    }

    @Transactional
    public void syncAllSchedules() {
        List<Job> jobs = jobRepository.findAll();
        for (Job job : jobs) {
            try {
                job.setNextExecutionTime(CronUtils.nextExecution(job.getCronExpression()));
                jobRepository.save(job);
                syncSchedule(job);
            } catch (Exception e) {
                log.warn("Could not sync job {}: {}", job.getId(), e.getMessage());
            }
        }
        log.info("Synchronized {} job schedules", jobs.size());
    }

    private JobKey jobKey(Long id) { return JobKey.jobKey("job-" + id, "tsjb"); }
    private TriggerKey triggerKey(Long id) { return TriggerKey.triggerKey("trigger-" + id, "tsjb"); }
}
