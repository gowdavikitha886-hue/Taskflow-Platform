package com.scheduler.controller;

import com.scheduler.service.NotificationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService notificationService;
    public NotificationController(NotificationService notificationService) { this.notificationService = notificationService; }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("notifications", notificationService.recent());
        model.addAttribute("pageTitle", "Notifications");
        model.addAttribute("activePage", "notifications");
        return "notifications";
    }

    @PostMapping("/{id}/read")
    public String markRead(@PathVariable Long id, RedirectAttributes ra) {
        notificationService.markRead(id);
        return "redirect:/notifications";
    }

    @PostMapping("/read-all")
    public String readAll(RedirectAttributes ra) {
        notificationService.markAllRead();
        ra.addFlashAttribute("success", "All notifications marked as read.");
        return "redirect:/notifications";
    }
}
