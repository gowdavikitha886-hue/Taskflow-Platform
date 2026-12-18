package com.scheduler.controller;

import com.scheduler.model.User;
import com.scheduler.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/users")
public class AdminController {
    private final UserService userService;
    public AdminController(UserService userService) { this.userService = userService; }

    @GetMapping
    public String users(Model model) {
        model.addAttribute("users", userService.findAll());
        model.addAttribute("pageTitle", "User Management");
        model.addAttribute("activePage", "users");
        return "users";
    }

    @PostMapping
    public String createUser(@RequestParam String name, @RequestParam String email,
                             @RequestParam String password, @RequestParam String role,
                             RedirectAttributes ra) {
        try {
            if (name.isBlank() || email.isBlank() || password.length() < 6) {
                ra.addFlashAttribute("error", "Name/email required and password must be at least 6 chars.");
                return "redirect:/users";
            }
            userService.register(name, email, password, role);
            ra.addFlashAttribute("success", "User created.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/users";
    }

    @PostMapping("/{id}/role")
    public String updateRole(@PathVariable Long id, @RequestParam String role, RedirectAttributes ra) {
        userService.findById(id).ifPresent(u -> { u.setRole(role); userService.save(u); });
        ra.addFlashAttribute("success", "Role updated.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        User current = userService.findByEmail(auth.getName()).orElse(null);
        if (current != null && current.getId().equals(id)) {
            ra.addFlashAttribute("error", "You cannot delete your own account.");
            return "redirect:/users";
        }
        userService.delete(id);
        ra.addFlashAttribute("success", "User deleted.");
        return "redirect:/users";
    }
}
