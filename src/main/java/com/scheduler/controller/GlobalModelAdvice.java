package com.scheduler.controller;

import com.scheduler.service.NotificationService;
import com.scheduler.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {
    private final NotificationService notificationService;
    private final UserService userService;

    public GlobalModelAdvice(NotificationService notificationService, UserService userService) {
        this.notificationService = notificationService;
        this.userService = userService;
    }

    @ModelAttribute("unreadNotificationCount")
    public long unreadNotificationCount() {
        try { return notificationService.unreadCount(); } catch (Exception e) { return 0; }
    }

    @ModelAttribute("currentUserName")
    public String currentUserName(Authentication auth) {
        if (auth == null) return "";
        return userService.findByEmail(auth.getName()).map(u -> u.getName()).orElse(auth.getName());
    }

    @ModelAttribute("currentUserRole")
    public String currentUserRole(Authentication auth) {
        if (auth == null) return "";
        return userService.findByEmail(auth.getName()).map(u -> u.getRole()).orElse("");
    }
}
