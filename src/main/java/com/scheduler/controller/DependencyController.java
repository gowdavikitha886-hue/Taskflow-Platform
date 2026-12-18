package com.scheduler.controller;

import com.scheduler.model.Job;
import com.scheduler.model.JobDependency;
import com.scheduler.repository.JobDependencyRepository;
import com.scheduler.repository.JobRepository;
import com.scheduler.service.JobService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/dependencies")
public class DependencyController {
    private final JobDependencyRepository dependencyRepository;
    private final JobRepository jobRepository;
    private final JobService jobService;

    public DependencyController(JobDependencyRepository dependencyRepository, JobRepository jobRepository, JobService jobService) {
        this.dependencyRepository = dependencyRepository;
        this.jobRepository = jobRepository;
        this.jobService = jobService;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("dependencies", dependencyRepository.findAllWithJobs());
        model.addAttribute("jobs", jobRepository.findAll());
        model.addAttribute("pageTitle", "Job Dependencies");
        model.addAttribute("activePage", "dependencies");
        return "dependencies";
    }

    @PostMapping
    public String add(@RequestParam Long jobId, @RequestParam Long dependsOnJobId,
                      @RequestParam(defaultValue = "true") boolean required, RedirectAttributes ra) {
        String err = jobService.validateDependency(jobId, dependsOnJobId);
        if (err != null) { ra.addFlashAttribute("error", err); return "redirect:/dependencies"; }
        Job job = jobRepository.findById(jobId).orElse(null);
        Job dependsOn = jobRepository.findById(dependsOnJobId).orElse(null);
        if (job == null || dependsOn == null) { ra.addFlashAttribute("error", "Job not found."); return "redirect:/dependencies"; }
        JobDependency d = new JobDependency();
        d.setJob(job); d.setDependsOn(dependsOn); d.setRequired(required);
        dependencyRepository.save(d);
        ra.addFlashAttribute("success", "Dependency added.");
        return "redirect:/dependencies";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        dependencyRepository.deleteById(id);
        ra.addFlashAttribute("success", "Dependency removed.");
        return "redirect:/dependencies";
    }
}
