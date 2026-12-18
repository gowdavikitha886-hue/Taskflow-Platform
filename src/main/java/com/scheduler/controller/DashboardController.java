package com.scheduler.controller;

import com.scheduler.model.Job;
import com.scheduler.model.JobExecution;
import com.scheduler.repository.ExecutionRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.repository.LogRepository;
import com.scheduler.repository.NotificationRepository;
import com.scheduler.service.JobService;
import com.scheduler.util.JobPriority;
import com.scheduler.util.JobStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class DashboardController {
    private final JobRepository jobRepository;
    private final ExecutionRepository executionRepository;
    private final JobService jobService;
    private final NotificationRepository notificationRepository;
    private final LogRepository logRepository;

    public DashboardController(JobRepository jobRepository, ExecutionRepository executionRepository,
                               JobService jobService, NotificationRepository notificationRepository, LogRepository logRepository) {
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.jobService = jobService;
        this.notificationRepository = notificationRepository;
        this.logRepository = logRepository;
    }

    @GetMapping({"/", "/dashboard"})
    public String dashboard(Model model) {
        long totalJobs = jobRepository.count();
        long runningJobs = jobRepository.countByStatus(JobStatus.RUNNING);
        long completed = executionRepository.countByStatus(JobStatus.COMPLETED);
        long failed = executionRepository.countByStatus(JobStatus.FAILED);
        long scheduled = jobRepository.countByStatus(JobStatus.SCHEDULED);
        Double avgMs = executionRepository.averageDuration();
        double avgSeconds = avgMs == null ? 0 : (avgMs / 1000.0);

        // simple trend: compare last 7 days vs previous 7 days
        long last7 = executionRepository.countSince(LocalDateTime.now().minusDays(7));
        long prev7 = executionRepository.countSince(LocalDateTime.now().minusDays(14)) - last7;
        String execTrend = trendLabel(last7, prev7);

        model.addAttribute("pageTitle", "Dashboard");
        model.addAttribute("activePage", "dashboard");
        model.addAttribute("totalJobs", totalJobs);
        model.addAttribute("runningJobs", runningJobs);
        model.addAttribute("completedExecutions", completed);
        model.addAttribute("failedJobs", failed);
        model.addAttribute("scheduledJobs", scheduled);
        model.addAttribute("avgExecutionTime", String.format("%.1fs", avgSeconds));
        model.addAttribute("execTrend", execTrend);
        model.addAttribute("recentJobs", jobService.findRecent());
        model.addAttribute("recentExecutions", executionRepository.findTop20ByOrderByStartedAtDesc().stream().limit(8).collect(Collectors.toList()));
        model.addAttribute("notifications", notificationRepository.findTop20ByOrderBySentAtDesc().stream().limit(5).collect(Collectors.toList()));
        return "dashboard";
    }

    @GetMapping("/api/dashboard/stats")
    @ResponseBody
    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalJobs", jobRepository.count());
        m.put("runningJobs", jobRepository.countByStatus(JobStatus.RUNNING));
        m.put("completedExecutions", executionRepository.countByStatus(JobStatus.COMPLETED));
        m.put("failedJobs", executionRepository.countByStatus(JobStatus.FAILED));
        m.put("scheduledJobs", jobRepository.countByStatus(JobStatus.SCHEDULED));
        Double avgMs = executionRepository.averageDuration();
        m.put("avgExecutionMs", avgMs == null ? 0 : avgMs);
        return m;
    }

    @GetMapping("/api/dashboard/charts")
    @ResponseBody
    public Map<String, Object> charts() {
        Map<String, Object> out = new LinkedHashMap<>();

        // last 7 days execution overview
        List<String> labels = new ArrayList<>();
        List<Long> success = new ArrayList<>();
        List<Long> failed = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd");
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            labels.add(day.format(fmt));
            LocalDateTime start = day.atStartOfDay();
            LocalDateTime end = day.plusDays(1).atStartOfDay();
            List<JobExecution> dayExecs = executionRepository.findAll().stream()
                    .filter(e -> e.getStartedAt() != null && !e.getStartedAt().isBefore(start) && e.getStartedAt().isBefore(end))
                    .collect(Collectors.toList());
            success.add(dayExecs.stream().filter(e -> e.getStatus() == JobStatus.COMPLETED).count());
            failed.add(dayExecs.stream().filter(e -> e.getStatus() == JobStatus.FAILED).count());
        }
        out.put("labels", labels);
        out.put("success", success);
        out.put("failed", failed);

        // status distribution
        Map<String, Long> statusDist = new LinkedHashMap<>();
        for (JobStatus s : JobStatus.values()) statusDist.put(s.name(), jobRepository.countByStatus(s));
        out.put("statusDist", statusDist);

        // priority distribution
        Map<String, Long> prio = new LinkedHashMap<>();
        List<Job> allJobs = jobRepository.findAll();
        for (JobPriority p : JobPriority.values()) prio.put(p.name(), allJobs.stream().filter(j -> j.getPriority() == p).count());
        out.put("priority", prio);

        // success vs failed totals
        out.put("totalSuccess", executionRepository.countByStatus(JobStatus.COMPLETED));
        out.put("totalFailed", executionRepository.countByStatus(JobStatus.FAILED));
        out.put("totalCancelled", executionRepository.countByStatus(JobStatus.CANCELLED));
        out.put("totalRunning", executionRepository.countByStatus(JobStatus.RUNNING));

        return out;
    }

    private String trendLabel(long current, long previous) {
        if (previous <= 0 && current > 0) return "+100%";
        if (previous <= 0) return "0%";
        long pct = Math.round(((current - previous) * 100.0) / previous);
        return (pct >= 0 ? "+" : "") + pct + "%";
    }
}
