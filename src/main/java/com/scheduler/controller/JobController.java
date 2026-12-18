package com.scheduler.controller;

import com.scheduler.model.Job;
import com.scheduler.model.JobDependency;
import com.scheduler.repository.JobDependencyRepository;
import com.scheduler.service.JobService;
import com.scheduler.service.TemplateService;
import com.scheduler.service.UserService;
import com.scheduler.util.CronUtils;
import com.scheduler.util.JobPriority;
import com.scheduler.util.JobStatus;
import com.scheduler.util.JobValidator;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/jobs")
public class JobController {
    private final JobService jobService;
    private final UserService userService;
    private final JobValidator jobValidator;
    private final TemplateService templateService;
    private final JobDependencyRepository dependencyRepository;

    public JobController(JobService jobService, UserService userService, JobValidator jobValidator,
                         TemplateService templateService, JobDependencyRepository dependencyRepository) {
        this.jobService = jobService;
        this.userService = userService;
        this.jobValidator = jobValidator;
        this.templateService = templateService;
        this.dependencyRepository = dependencyRepository;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String status,
                       @RequestParam(required = false) String priority,
                       Model model) {
        List<Job> jobs = jobService.findAll();
        if (q != null && !q.isBlank()) {
            String ql = q.toLowerCase();
            jobs = jobs.stream().filter(j -> (j.getName() != null && j.getName().toLowerCase().contains(ql))
                    || (j.getDescription() != null && j.getDescription().toLowerCase().contains(ql))).toList();
        }
        if (status != null && !status.isBlank()) {
            jobs = jobs.stream().filter(j -> j.getStatus() != null && j.getStatus().name().equals(status)).toList();
        }
        if (priority != null && !priority.isBlank()) {
            jobs = jobs.stream().filter(j -> j.getPriority() != null && j.getPriority().name().equals(priority)).toList();
        }
        model.addAttribute("jobs", jobs);
        model.addAttribute("q", q);
        model.addAttribute("statusFilter", status);
        model.addAttribute("priorityFilter", priority);
        model.addAttribute("pageTitle", "All Jobs");
        model.addAttribute("activePage", "jobs");
        return "jobs";
    }

    @GetMapping("/new")
    public String createForm(@RequestParam(required = false) Long templateId, Model model) {
        Job job = new Job();
        if (templateId != null) {
            templateService.findById(templateId).ifPresent(t -> {
                job.setName(t.getName());
                job.setDescription(t.getDescription());
                job.setJobType(t.getJobType());
                job.setCronExpression(t.getCronExpression());
                if (t.getPriority() != null) job.setPriority(JobPriority.valueOf(t.getPriority()));
                job.setTaskConfig(t.getTaskConfig());
                job.setMaxRetries(t.getMaxRetries());
                job.setTimeoutSeconds(t.getTimeoutSeconds());
            });
        }
        model.addAttribute("job", job);
        model.addAttribute("templates", templateService.findAll());
        model.addAttribute("mode", "create");
        model.addAttribute("pageTitle", "Create Job");
        model.addAttribute("activePage", "create-job");
        addFormMeta(model);
        return "job-form";
    }

    @PostMapping
    public String create(@ModelAttribute Job job, Authentication auth, RedirectAttributes ra, Model model) {
        return saveJob(job, auth, ra, model, true);
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        return jobService.findById(id).map(job -> {
            model.addAttribute("job", job);
            model.addAttribute("dependencies", dependencyRepository.findByJobId(id));
            model.addAttribute("dependents", dependencyRepository.findByDependsOnId(id));
            model.addAttribute("pageTitle", "Job Details");
            model.addAttribute("activePage", "jobs");
            model.addAttribute("cronDescription", CronUtils.describe(job.getCronExpression()));
            return "job-details";
        }).orElseGet(() -> { ra.addFlashAttribute("error", "Job not found."); return "redirect:/jobs"; });
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes ra) {
        return jobService.findById(id).map(job -> {
            model.addAttribute("job", job);
            model.addAttribute("templates", templateService.findAll());
            model.addAttribute("mode", "edit");
            model.addAttribute("pageTitle", "Edit Job");
            model.addAttribute("activePage", "jobs");
            addFormMeta(model);
            return "job-form";
        }).orElseGet(() -> { ra.addFlashAttribute("error", "Job not found."); return "redirect:/jobs"; });
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @ModelAttribute Job job, Authentication auth, RedirectAttributes ra, Model model) {
        job.setId(id);
        return saveJob(job, auth, ra, model, false);
    }

    private String saveJob(Job job, Authentication auth, RedirectAttributes ra, Model model, boolean create) {
        String err = jobValidator.validate(job);
        if (err != null) {
            model.addAttribute("error", err);
            model.addAttribute("job", job);
            model.addAttribute("mode", create ? "create" : "edit");
            model.addAttribute("templates", templateService.findAll());
            model.addAttribute("pageTitle", create ? "Create Job" : "Edit Job");
            model.addAttribute("activePage", create ? "create-job" : "jobs");
            addFormMeta(model);
            return "job-form";
        }
        try {
            if (!create) {
                Job existing = jobService.findById(job.getId()).orElseThrow(() -> new IllegalArgumentException("Job not found"));
                job.setCreatedBy(existing.getCreatedBy());
                job.setCreatedAt(existing.getCreatedAt());
                job.setLastExecutionTime(existing.getLastExecutionTime());
                if (job.getStatus() == null) job.setStatus(existing.getStatus());
            } else {
                userService.findByEmail(auth.getName()).ifPresent(job::setCreatedBy);
                if (job.getStatus() == null) job.setStatus(JobStatus.SCHEDULED);
            }
            if (!job.isEnabled()) job.setStatus(JobStatus.DISABLED);
            jobService.save(job);
            ra.addFlashAttribute("success", create ? "Job created successfully." : "Job updated successfully.");
            return "redirect:/jobs";
        } catch (Exception e) {
            model.addAttribute("error", "Could not save job: " + e.getMessage());
            model.addAttribute("job", job);
            model.addAttribute("mode", create ? "create" : "edit");
            model.addAttribute("templates", templateService.findAll());
            model.addAttribute("pageTitle", create ? "Create Job" : "Edit Job");
            model.addAttribute("activePage", create ? "create-job" : "jobs");
            addFormMeta(model);
            return "job-form";
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        try { jobService.delete(id); ra.addFlashAttribute("success", "Job deleted."); }
        catch (Exception e) { ra.addFlashAttribute("error", "Delete failed: " + e.getMessage()); }
        return "redirect:/jobs";
    }

    @PostMapping("/{id}/run")
    public String run(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try { jobService.runNow(id, "MANUAL:" + auth.getName()); ra.addFlashAttribute("success", "Job execution started."); }
        catch (Exception e) { ra.addFlashAttribute("error", "Could not run job: " + e.getMessage()); }
        return "redirect:/jobs";
    }

    @PostMapping("/{id}/pause")
    public String pause(@PathVariable Long id, RedirectAttributes ra) {
        try { jobService.pauseJob(id); ra.addFlashAttribute("success", "Job paused."); }
        catch (Exception e) { ra.addFlashAttribute("error", "Pause failed: " + e.getMessage()); }
        return "redirect:/jobs";
    }

    @PostMapping("/{id}/resume")
    public String resume(@PathVariable Long id, RedirectAttributes ra) {
        try { jobService.resumeJob(id); ra.addFlashAttribute("success", "Job resumed."); }
        catch (Exception e) { ra.addFlashAttribute("error", "Resume failed: " + e.getMessage()); }
        return "redirect:/jobs";
    }

    @GetMapping("/api/cron/describe")
    @ResponseBody
    public java.util.Map<String, Object> describeCron(@RequestParam String expr) {
        java.util.Map<String, Object> m = new java.util.HashMap<>();
        m.put("valid", CronUtils.isValid(expr));
        m.put("description", CronUtils.describe(expr));
        m.put("next", CronUtils.nextExecution(expr) == null ? null : CronUtils.nextExecution(expr).toString());
        return m;
    }

    private void addFormMeta(Model model) {
        model.addAttribute("priorities", JobPriority.values());
        model.addAttribute("types", List.of("DB_BACKUP_SIM","EMAIL_NOTIFICATION_SIM","DATA_SYNC_SIM","REPORT_GENERATION","API_HEALTH_CHECK","CUSTOM_JAVA"));
    }
}
