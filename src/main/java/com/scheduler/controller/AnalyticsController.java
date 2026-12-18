package com.scheduler.controller;

import com.scheduler.repository.ExecutionRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.service.JobService;
import com.scheduler.util.CronUtils;
import com.scheduler.util.JobStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class AnalyticsController {
    private final JobRepository jobRepository;
    private final ExecutionRepository executionRepository;
    private final JobService jobService;

    public AnalyticsController(JobRepository jobRepository, ExecutionRepository executionRepository, JobService jobService) {
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.jobService = jobService;
    }

    @GetMapping("/analytics")
    public String analytics(Model model) {
        model.addAttribute("pageTitle", "Analytics");
        model.addAttribute("activePage", "analytics");
        model.addAttribute("totalJobs", jobRepository.count());
        model.addAttribute("totalExecutions", executionRepository.count());
        model.addAttribute("successRate", successRate());
        Double avg = executionRepository.averageDuration();
        model.addAttribute("avgDuration", avg == null ? "0s" : String.format("%.1fs", avg / 1000.0));
        return "analytics";
    }

    @GetMapping("/calendar")
    public String calendar(Model model) {
        model.addAttribute("pageTitle", "Calendar & Schedule");
        model.addAttribute("activePage", "calendar");
        model.addAttribute("jobs", jobService.findAll());
        return "calendar";
    }

    @GetMapping("/api/calendar/events")
    @ResponseBody
    public List<Map<String, Object>> events() {
        List<Map<String, Object>> events = new ArrayList<>();
        jobService.findAll().forEach(job -> {
            // show next 10 occurrences approximation by using nextExecution repeatedly is tricky without Quartz calendar;
            // we show next execution + basic info
            LocalDateTime next = CronUtils.nextExecution(job.getCronExpression());
            if (next != null) {
                Map<String, Object> e = new HashMap<>();
                e.put("id", job.getId());
                e.put("title", job.getName());
                e.put("start", next.toString());
                e.put("priority", job.getPriority().name());
                e.put("status", job.getStatus().name());
                e.put("cron", job.getCronExpression());
                e.put("description", CronUtils.describe(job.getCronExpression()));
                events.add(e);
            }
        });
        return events;
    }

    @GetMapping("/settings")
    public String settings(Model model) {
        model.addAttribute("pageTitle", "Settings");
        model.addAttribute("activePage", "settings");
        return "settings";
    }

    private String successRate() {
        long total = executionRepository.count();
        if (total == 0) return "N/A";
        long ok = executionRepository.countByStatus(JobStatus.COMPLETED);
        return Math.round((ok * 100.0) / total) + "%";
    }
}
