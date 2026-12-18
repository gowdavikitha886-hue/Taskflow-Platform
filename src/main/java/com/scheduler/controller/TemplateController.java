package com.scheduler.controller;

import com.scheduler.model.JobTemplate;
import com.scheduler.service.TemplateService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/templates")
public class TemplateController {
    private final TemplateService templateService;
    public TemplateController(TemplateService templateService) { this.templateService = templateService; }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("templates", templateService.findAll());
        model.addAttribute("template", new JobTemplate());
        model.addAttribute("pageTitle", "Job Templates");
        model.addAttribute("activePage", "templates");
        return "templates";
    }

    @PostMapping
    public String save(@ModelAttribute JobTemplate template, RedirectAttributes ra) {
        if (template.getName() == null || template.getName().isBlank()) {
            ra.addFlashAttribute("error", "Template name is required.");
            return "redirect:/templates";
        }
        templateService.save(template);
        ra.addFlashAttribute("success", "Template saved.");
        return "redirect:/templates";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        templateService.delete(id);
        ra.addFlashAttribute("success", "Template deleted.");
        return "redirect:/templates";
    }
}
