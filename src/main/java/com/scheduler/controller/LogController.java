package com.scheduler.controller;

import com.scheduler.model.JobLog;
import com.scheduler.repository.ExecutionRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.repository.LogRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/logs")
public class LogController {
    private final LogRepository logRepository;
    private final JobRepository jobRepository;
    private final ExecutionRepository executionRepository;

    public LogController(LogRepository logRepository, JobRepository jobRepository, ExecutionRepository executionRepository) {
        this.logRepository = logRepository;
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
    }

    @GetMapping
    public String logs(@RequestParam(required = false) String level,
                       @RequestParam(required = false) Long jobId,
                       @RequestParam(required = false) String q,
                       Model model) {
        List<JobLog> logs = logRepository.findAll().stream()
                .sorted(Comparator.comparing(JobLog::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(500).collect(Collectors.toList());
        if (level != null && !level.isBlank()) {
            logs = logs.stream().filter(l -> level.equalsIgnoreCase(l.getLogLevel())).collect(Collectors.toList());
        }
        if (jobId != null) {
            logs = logs.stream().filter(l -> l.getExecution() != null && l.getExecution().getJob() != null && jobId.equals(l.getExecution().getJob().getId())).collect(Collectors.toList());
        }
        if (q != null && !q.isBlank()) {
            String ql = q.toLowerCase();
            logs = logs.stream().filter(l -> (l.getMessage() != null && l.getMessage().toLowerCase().contains(ql))
                    || (l.getLogLevel() != null && l.getLogLevel().toLowerCase().contains(ql))).collect(Collectors.toList());
        }
        model.addAttribute("logs", logs);
        model.addAttribute("jobs", jobRepository.findAll());
        model.addAttribute("level", level);
        model.addAttribute("jobId", jobId);
        model.addAttribute("q", q);
        model.addAttribute("pageTitle", "Job Logs");
        model.addAttribute("activePage", "logs");
        return "logs";
    }

    @GetMapping("/execution/{executionId}")
    public String executionLogs(@PathVariable Long executionId, Model model, RedirectAttributes ra) {
        return executionRepository.findById(executionId).map(ex -> {
            model.addAttribute("execution", ex);
            model.addAttribute("logs", logRepository.findByExecutionIdOrderByTimestampAsc(executionId));
            model.addAttribute("pageTitle", "Execution Logs");
            model.addAttribute("activePage", "logs");
            return "execution-logs";
        }).orElseGet(() -> { ra.addFlashAttribute("error", "Execution not found."); return "redirect:/logs"; });
    }

    @GetMapping("/download/{executionId}")
    public void download(@PathVariable Long executionId, HttpServletResponse response) throws IOException {
        var exOpt = executionRepository.findById(executionId);
        if (exOpt.isEmpty()) { response.sendError(404); return; }
        var ex = exOpt.get();
        response.setContentType("text/plain");
        response.setHeader("Content-Disposition", "attachment; filename=execution-" + executionId + ".log");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        StringBuilder sb = new StringBuilder();
        sb.append("Execution #").append(executionId).append(" - Job: ").append(ex.getJob().getName()).append("\n");
        sb.append("Status: ").append(ex.getStatus()).append("  Exit: ").append(ex.getExitCode()).append("\n\n");
        for (JobLog l : logRepository.findByExecutionIdOrderByTimestampAsc(executionId)) {
            sb.append("[").append(l.getTimestamp() == null ? "" : l.getTimestamp().format(fmt)).append("] ")
              .append("[").append(l.getLogLevel()).append("] ")
              .append("[").append(l.getSource()).append("] ")
              .append(l.getMessage()).append("\n");
        }
        response.getWriter().write(sb.toString());
    }
}
