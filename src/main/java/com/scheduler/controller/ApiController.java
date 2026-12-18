package com.scheduler.controller;

import com.scheduler.model.Job;
import com.scheduler.model.JobExecution;
import com.scheduler.model.JobLog;
import com.scheduler.model.Notification;
import com.scheduler.repository.ExecutionRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.repository.LogRepository;
import com.scheduler.service.JobService;
import com.scheduler.service.NotificationService;
import com.scheduler.service.TemplateService;
import com.scheduler.util.CronUtils;
import com.scheduler.util.JobValidator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final JobRepository jobRepository;
    private final ExecutionRepository executionRepository;
    private final LogRepository logRepository;
    private final JobService jobService;
    private final JobValidator jobValidator;
    private final NotificationService notificationService;
    private final TemplateService templateService;

    public ApiController(JobRepository jobRepository, ExecutionRepository executionRepository, LogRepository logRepository,
                         JobService jobService, JobValidator jobValidator, NotificationService notificationService, TemplateService templateService) {
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.logRepository = logRepository;
        this.jobService = jobService;
        this.jobValidator = jobValidator;
        this.notificationService = notificationService;
        this.templateService = templateService;
    }

    @GetMapping("/jobs")
    public List<Map<String, Object>> jobs() { return jobRepository.findAll().stream().map(this::jobMap).toList(); }

    @GetMapping("/jobs/{id}")
    public ResponseEntity<?> job(@PathVariable Long id) {
        return jobRepository.findById(id).<ResponseEntity<?>>map(j -> ResponseEntity.ok(jobMap(j)))
                .orElseGet(() -> ResponseEntity.status(404).body(Map.of("error", "Job not found")));
    }

    @PostMapping("/jobs")
    public ResponseEntity<?> createJob(@RequestBody Job job) {
        String err = jobValidator.validate(job);
        if (err != null) return ResponseEntity.badRequest().body(Map.of("error", err));
        Job saved = jobService.save(job);
        return ResponseEntity.status(201).body(jobMap(saved));
    }

    @PostMapping("/jobs/{id}/run")
    public ResponseEntity<?> runJob(@PathVariable Long id) {
        try { jobService.runNow(id, "API"); return ResponseEntity.accepted().body(Map.of("message", "Execution started", "jobId", id)); }
        catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", e.getMessage())); }
    }

    @DeleteMapping("/jobs/{id}")
    public ResponseEntity<?> deleteJob(@PathVariable Long id) {
        try { jobService.delete(id); return ResponseEntity.ok(Map.of("message", "Deleted")); }
        catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", e.getMessage())); }
    }

    @GetMapping("/executions")
    public List<Map<String, Object>> executions() {
        return executionRepository.findAllWithJob().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId()); m.put("jobId", e.getJob().getId()); m.put("jobName", e.getJob().getName());
            m.put("status", e.getStatus().name()); m.put("startedAt", e.getStartedAt());
            m.put("completedAt", e.getCompletedAt()); m.put("durationMs", e.getDuration());
            m.put("exitCode", e.getExitCode()); m.put("executor", e.getExecutor()); return m;
        }).toList();
    }

    @GetMapping("/logs")
    public List<Map<String, Object>> logs(@RequestParam(required = false) Long executionId) {
        List<JobLog> list = executionId != null ? logRepository.findByExecutionIdOrderByTimestampAsc(executionId) : logRepository.findTop200ByOrderByTimestampDesc();
        return list.stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId()); m.put("executionId", l.getExecution().getId());
            m.put("level", l.getLogLevel()); m.put("message", l.getMessage());
            m.put("timestamp", l.getTimestamp()); m.put("source", l.getSource()); return m;
        }).toList();
    }

    @GetMapping("/templates")
    public Object templates() { return templateService.findAll(); }

    @GetMapping("/notifications")
    public List<Notification> notifications() { return notificationService.recent(); }

    private Map<String, Object> jobMap(Job j) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", j.getId()); m.put("name", j.getName()); m.put("description", j.getDescription());
        m.put("cronExpression", j.getCronExpression()); m.put("cronDescription", CronUtils.describe(j.getCronExpression()));
        m.put("priority", j.getPriority()); m.put("status", j.getStatus()); m.put("jobType", j.getJobType());
        m.put("enabled", j.isEnabled()); m.put("nextExecutionTime", j.getNextExecutionTime());
        m.put("lastExecutionTime", j.getLastExecutionTime()); m.put("maxRetries", j.getMaxRetries());
        m.put("timeoutSeconds", j.getTimeoutSeconds());
        return m;
    }
}
