package com.scheduler.controller;

import com.scheduler.model.JobExecution;
import com.scheduler.repository.ExecutionRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.service.ExecutionService;
import com.scheduler.util.JobStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/executions")
public class ExecutionController {
    private final ExecutionRepository executionRepository;
    private final ExecutionService executionService;
    private final JobRepository jobRepository;

    public ExecutionController(ExecutionRepository executionRepository, ExecutionService executionService, JobRepository jobRepository) {
        this.executionRepository = executionRepository;
        this.executionService = executionService;
        this.jobRepository = jobRepository;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String status,
                       @RequestParam(required = false) Long jobId,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) String q,
                       Model model) {
        List<JobExecution> list = executionRepository.findAllWithJob();
        if (status != null && !status.isBlank()) {
            list = list.stream().filter(e -> e.getStatus() != null && e.getStatus().name().equals(status)).collect(Collectors.toList());
        }
        if (jobId != null) {
            list = list.stream().filter(e -> e.getJob() != null && jobId.equals(e.getJob().getId())).collect(Collectors.toList());
        }
        if (from != null) {
            LocalDateTime f = from.atStartOfDay();
            list = list.stream().filter(e -> e.getStartedAt() != null && !e.getStartedAt().isBefore(f)).collect(Collectors.toList());
        }
        if (to != null) {
            LocalDateTime t = to.plusDays(1).atStartOfDay();
            list = list.stream().filter(e -> e.getStartedAt() != null && e.getStartedAt().isBefore(t)).collect(Collectors.toList());
        }
        if (q != null && !q.isBlank()) {
            String ql = q.toLowerCase();
            list = list.stream().filter(e -> (e.getJob() != null && e.getJob().getName().toLowerCase().contains(ql))
                    || String.valueOf(e.getId()).contains(ql)).collect(Collectors.toList());
        }
        list.sort(Comparator.comparing(JobExecution::getStartedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        model.addAttribute("executions", list);
        model.addAttribute("jobs", jobRepository.findAll());
        model.addAttribute("statusFilter", status);
        model.addAttribute("jobIdFilter", jobId);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("q", q);
        model.addAttribute("pageTitle", "Executions");
        model.addAttribute("activePage", "executions");
        return "executions";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        return executionRepository.findById(id).map(ex -> {
            model.addAttribute("execution", ex);
            model.addAttribute("logs", ex.getLogs());
            model.addAttribute("pageTitle", "Execution Details");
            model.addAttribute("activePage", "executions");
            return "execution-details";
        }).orElseGet(() -> { ra.addFlashAttribute("error", "Execution not found."); return "redirect:/executions"; });
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes ra) {
        boolean cancelled = executionService.cancelExecution(id);
        ra.addFlashAttribute("success", cancelled ? "Cancellation requested." : "Execution was not actively running; status updated if applicable.");
        return "redirect:/executions/" + id;
    }

    @PostMapping("/{id}/retry")
    public String retry(@PathVariable Long id, RedirectAttributes ra) {
        return executionRepository.findById(id).map(ex -> {
            try {
                executionService.runJobAsync(ex.getJob().getId(), "RETRY-MANUAL");
                ra.addFlashAttribute("success", "Retry started.");
            } catch (Exception e) {
                ra.addFlashAttribute("error", "Retry failed: " + e.getMessage());
            }
            return "redirect:/executions";
        }).orElseGet(() -> { ra.addFlashAttribute("error", "Execution not found."); return "redirect:/executions"; });
    }

    @GetMapping("/api/running")
    @ResponseBody
    public List<java.util.Map<String, Object>> running() {
        return executionRepository.findByStatusWithJob(JobStatus.RUNNING).stream().map(e -> {
            java.util.Map<String, Object> m = new java.util.HashMap<>();
            m.put("id", e.getId());
            m.put("jobName", e.getJob().getName());
            m.put("status", e.getStatus().name());
            m.put("startedAt", e.getStartedAt() == null ? null : e.getStartedAt().toString());
            return m;
        }).collect(Collectors.toList());
    }
}
