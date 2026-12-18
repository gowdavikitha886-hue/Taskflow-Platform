package com.scheduler.service;

import com.scheduler.model.Job;
import com.scheduler.model.JobExecution;
import com.scheduler.model.JobLog;
import com.scheduler.repository.ExecutionRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.repository.LogRepository;
import com.scheduler.util.JobStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Consumer;

@Service
public class ExecutionService {
    private static final Logger log = LoggerFactory.getLogger(ExecutionService.class);
    private final ExecutionRepository executionRepository;
    private final LogRepository logRepository;
    private final JobRepository jobRepository;
    private final NotificationService notificationService;
    private final Executor taskExecutor;
    private final Map<Long, Future<?>> runningTasks = new ConcurrentHashMap<>();

    public ExecutionService(ExecutionRepository executionRepository, LogRepository logRepository,
                            JobRepository jobRepository, NotificationService notificationService,
                            @Qualifier("jobExecutor") Executor taskExecutor) {
        this.executionRepository = executionRepository;
        this.logRepository = logRepository;
        this.jobRepository = jobRepository;
        this.notificationService = notificationService;
        this.taskExecutor = taskExecutor;
    }

    @Transactional
    public JobExecution createExecution(Job job, String executor, int attempt) {
        JobExecution ex = new JobExecution();
        ex.setJob(job);
        ex.setStartedAt(LocalDateTime.now());
        ex.setStatus(JobStatus.RUNNING);
        ex.setExecutor(executor);
        ex.setAttemptNumber(attempt);
        return executionRepository.save(ex);
    }

    @Transactional
    public void appendLog(JobExecution execution, String level, String message, String source) {
        JobLog l = new JobLog();
        l.setExecution(execution);
        l.setLogLevel(level);
        l.setMessage(message);
        l.setSource(source == null ? "SYSTEM" : source);
        l.setTimestamp(LocalDateTime.now());
        logRepository.save(l);
    }

    public void runJobAsync(Long jobId, String executor) {
        taskExecutor.execute(() -> jobRepository.findById(jobId).ifPresent(job -> runJob(job, executor, 1)));
    }

    public void runJob(Job job, String executor, int attempt) {
        Job managed = jobRepository.findById(job.getId()).orElse(null);
        if (managed == null) return;

        JobExecution execution = createExecution(managed, executor, attempt);
        Long execId = execution.getId();

        managed.setStatus(JobStatus.RUNNING);
        jobRepository.save(managed);

        appendLog(execution, "INFO", "Execution started for job '" + managed.getName() + "' (type=" + managed.getJobType() + ", attempt=" + attempt + ")", "ENGINE");
        log.info("Running job {} execution {}", managed.getId(), execId);

        ExecutorService single = Executors.newSingleThreadExecutor();
        Future<?> future = single.submit(() -> executeTask(managed, execution));
        runningTasks.put(execId, future);

        boolean success = false;
        String error = null;
        try {
            future.get(Math.max(5, managed.getTimeoutSeconds()), TimeUnit.SECONDS);
            success = true;
        } catch (TimeoutException te) {
            future.cancel(true);
            error = "Execution timed out after " + managed.getTimeoutSeconds() + " seconds.";
            appendLog(execution, "ERROR", error, "ENGINE");
        } catch (CancellationException ce) {
            error = "Execution was cancelled.";
            appendLog(execution, "WARN", error, "ENGINE");
        } catch (Exception e) {
            error = "Execution failed: " + rootMessage(e);
            appendLog(execution, "ERROR", error, "ENGINE");
        } finally {
            runningTasks.remove(execId);
            single.shutdownNow();
        }

        JobExecution finished = executionRepository.findById(execId).orElse(execution);
        finished.setCompletedAt(LocalDateTime.now());
        finished.setDuration(Duration.between(finished.getStartedAt(), finished.getCompletedAt()).toMillis());
        if (error != null && error.contains("cancelled")) {
            finished.setStatus(JobStatus.CANCELLED);
            finished.setExitCode(130);
            finished.setErrorMessage(error);
        } else if (success) {
            finished.setStatus(JobStatus.COMPLETED);
            finished.setExitCode(0);
            appendLog(finished, "INFO", "Execution completed successfully in " + finished.getDuration() + " ms.", "ENGINE");
        } else {
            finished.setStatus(JobStatus.FAILED);
            finished.setExitCode(1);
            finished.setErrorMessage(error);
        }
        executionRepository.save(finished);

        Job jobToUpdate = jobRepository.findById(managed.getId()).orElse(managed);
        jobToUpdate.setLastExecutionTime(finished.getCompletedAt());
        if (finished.getStatus() == JobStatus.COMPLETED) {
            jobToUpdate.setStatus(JobStatus.SCHEDULED);
            jobRepository.save(jobToUpdate);
            String recipient = jobToUpdate.getCreatedBy() != null ? jobToUpdate.getCreatedBy().getEmail() : "system";
            notificationService.notify(recipient, "Job completed: " + jobToUpdate.getName(),
                    "Job '" + jobToUpdate.getName() + "' completed successfully in " + finished.getDuration() + " ms.", "SUCCESS", jobToUpdate);
        } else if (finished.getStatus() == JobStatus.FAILED) {
            if (attempt < Math.max(1, jobToUpdate.getMaxRetries())) {
                appendLog(finished, "WARN", "Scheduling retry attempt " + (attempt + 1) + " of " + jobToUpdate.getMaxRetries() + "...", "ENGINE");
                jobToUpdate.setStatus(JobStatus.SCHEDULED);
                jobRepository.save(jobToUpdate);
                try { Thread.sleep(1500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
                runJob(jobToUpdate, "RETRY", attempt + 1);
                return;
            } else {
                jobToUpdate.setStatus(JobStatus.FAILED);
                jobRepository.save(jobToUpdate);
                String recipient = jobToUpdate.getCreatedBy() != null ? jobToUpdate.getCreatedBy().getEmail() : "system";
                notificationService.notify(recipient, "Job failed: " + jobToUpdate.getName(),
                        "Job '" + jobToUpdate.getName() + "' failed: " + (error == null ? "Unknown error" : error), "FAILURE", jobToUpdate);
            }
        } else if (finished.getStatus() == JobStatus.CANCELLED) {
            jobToUpdate.setStatus(JobStatus.CANCELLED);
            jobRepository.save(jobToUpdate);
            String recipient = jobToUpdate.getCreatedBy() != null ? jobToUpdate.getCreatedBy().getEmail() : "system";
            notificationService.notify(recipient, "Job cancelled: " + jobToUpdate.getName(),
                    "Job '" + jobToUpdate.getName() + "' was cancelled.", "WARNING", jobToUpdate);
        }
    }

    private void executeTask(Job job, JobExecution execution) {
        String type = job.getJobType() == null ? "CUSTOM_JAVA" : job.getJobType();
        Consumer<String> info = msg -> appendLog(execution, "INFO", msg, type);
        Consumer<String> debug = msg -> appendLog(execution, "DEBUG", msg, type);
        try {
            switch (type) {
                case "DB_BACKUP_SIM" -> {
                    info.accept("Initializing database backup simulation...");
                    debug.accept("Connecting to backup target: " + safeConfig(job, "target", "primary-db"));
                    sleep(800);
                    info.accept("Snapshotting tables and metadata...");
                    sleep(1000);
                    info.accept("Compressing backup archive (simulated)...");
                    sleep(800);
                    info.accept("Backup artifact created: backup-" + System.currentTimeMillis() + ".sql.gz");
                }
                case "EMAIL_NOTIFICATION_SIM" -> {
                    info.accept("Preparing notification batch...");
                    String to = safeConfig(job, "recipient", "ops@example.com");
                    debug.accept("Recipient: " + to);
                    sleep(700);
                    info.accept("Rendering email template...");
                    sleep(700);
                    info.accept("Email dispatch simulated successfully to " + to);
                }
                case "DATA_SYNC_SIM" -> {
                    info.accept("Starting data synchronization simulation...");
                    debug.accept("Source: " + safeConfig(job, "source", "CRM") + " -> Target: " + safeConfig(job, "target", "Warehouse"));
                    for (int i = 1; i <= 5; i++) {
                        sleep(400);
                        info.accept("Synced batch " + i + "/5 (" + (i * 20) + "%).");
                    }
                    info.accept("Data synchronization completed. 1250 records processed (simulated).");
                }
                case "REPORT_GENERATION" -> {
                    info.accept("Generating report...");
                    debug.accept("Report type: " + safeConfig(job, "report", "Weekly Operations"));
                    sleep(900);
                    info.accept("Aggregating metrics and execution history...");
                    sleep(900);
                    info.accept("Report generated: report-" + job.getId() + "-" + System.currentTimeMillis() + ".pdf (simulated).");
                }
                case "API_HEALTH_CHECK" -> {
                    String url = safeConfig(job, "url", "https://example.com/health");
                    info.accept("Performing API health check for " + url);
                    sleep(700);
                    try {
                        java.net.URL u = java.net.URI.create(url).toURL();
                        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) u.openConnection();
                        conn.setRequestMethod("GET");
                        conn.setConnectTimeout(5000);
                        conn.setReadTimeout(5000);
                        conn.setInstanceFollowRedirects(true);
                        int code = conn.getResponseCode();
                        info.accept("Received HTTP status: " + code);
                        conn.disconnect();
                        if (code >= 200 && code < 400) {
                            info.accept("Health check PASSED.");
                        } else {
                            throw new RuntimeException("Health check failed with HTTP " + code);
                        }
                    } catch (RuntimeException e) {
                        throw e;
                    } catch (Exception e) {
                        throw new RuntimeException("Health check error: " + e.getMessage(), e);
                    }
                }
                case "CUSTOM_JAVA" -> {
                    info.accept("Executing custom Java task handler...");
                    debug.accept("Config: " + safeConfig(job, "message", "No config provided"));
                    sleep(1000);
                    info.accept("Custom task logic completed safely (predefined handler).");
                }
                default -> {
                    info.accept("Unknown job type '" + type + "', running default safe handler.");
                    sleep(1000);
                    info.accept("Default task completed.");
                }
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private String safeConfig(Job job, String key, String def) {
        String cfg = job.getTaskConfig();
        if (cfg == null) return def;
        for (String part : cfg.split("[;\\n]")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].trim().equalsIgnoreCase(key)) return kv[1].trim();
        }
        return def;
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new RuntimeException("Interrupted"); }
    }

    private String rootMessage(Throwable t) {
        Throwable r = t;
        while (r.getCause() != null && r.getCause() != r) r = r.getCause();
        return r.getMessage() == null ? r.toString() : r.getMessage();
    }

    public boolean cancelExecution(Long executionId) {
        Future<?> f = runningTasks.get(executionId);
        if (f != null) return f.cancel(true);
        // also mark DB record if it's still running
        executionRepository.findById(executionId).ifPresent(ex -> {
            if (ex.getStatus() == JobStatus.RUNNING) {
                ex.setStatus(JobStatus.CANCELLED);
                ex.setCompletedAt(LocalDateTime.now());
                ex.setExitCode(130);
                ex.setErrorMessage("Cancelled by user.");
                if (ex.getStartedAt() != null) ex.setDuration(Duration.between(ex.getStartedAt(), ex.getCompletedAt()).toMillis());
                executionRepository.save(ex);
                Job job = ex.getJob();
                job.setStatus(JobStatus.CANCELLED);
                jobRepository.save(job);
            }
        });
        return false;
    }

    public boolean isRunning(Long executionId) {
        Future<?> f = runningTasks.get(executionId);
        return f != null && !f.isDone();
    }
}
