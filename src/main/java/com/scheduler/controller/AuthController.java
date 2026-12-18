package com.scheduler.controller;

import com.scheduler.model.User;
import com.scheduler.service.UserService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {
    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String loginPage(Authentication auth) {
        if (auth != null && auth.isAuthenticated()) return "redirect:/dashboard";
        return "login";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    public String register(@ModelAttribute("form") RegisterForm form, BindingResult br, RedirectAttributes ra, Model model) {
        if (form.getName() == null || form.getName().trim().length() < 2) br.rejectValue("name", "name", "Name must be at least 2 characters.");
        if (form.getEmail() == null || !form.getEmail().contains("@")) br.rejectValue("email", "email", "Enter a valid email.");
        if (form.getPassword() == null || form.getPassword().length() < 6) br.rejectValue("password", "password", "Password must be at least 6 characters.");
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())) br.rejectValue("confirmPassword", "confirmPassword", "Passwords do not match.");
        if (userService.findByEmail(form.getEmail() == null ? "" : form.getEmail()).isPresent()) br.rejectValue("email", "email", "Email is already registered.");
        if (br.hasErrors()) return "register";
        try {
            userService.register(form.getName(), form.getEmail(), form.getPassword(), "VIEWER");
            ra.addFlashAttribute("success", "Account created. Please sign in.");
            return "redirect:/login";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        }
    }

    @GetMapping("/access-denied")
    public String accessDenied() { return "access-denied"; }

    @GetMapping("/profile")
    public String profile(Authentication auth, Model model) {
        User user = userService.findByEmail(auth.getName()).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute("pageTitle", "Profile");
        model.addAttribute("activePage", "profile");
        return "profile";
    }

    @PostMapping("/profile")
    public String updateProfile(Authentication auth, @RequestParam String name, @RequestParam(required = false) String password,
                                RedirectAttributes ra) {
        User user = userService.findByEmail(auth.getName()).orElseThrow();
        if (name == null || name.trim().length() < 2) {
            ra.addFlashAttribute("error", "Name must be at least 2 characters.");
            return "redirect:/profile";
        }
        user.setName(name.trim());
        if (password != null && !password.isBlank()) {
            if (password.length() < 6) {
                ra.addFlashAttribute("error", "Password must be at least 6 characters.");
                return "redirect:/profile";
            }
            // encode via service save hack: set raw then register logic not used; so encode manually
            // simpler: use a dedicated method
            user.setPassword(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(password));
        }
        userService.save(user);
        ra.addFlashAttribute("success", "Profile updated.");
        return "redirect:/profile";
    }

    public static class RegisterForm {
        private String name;
        private String email;
        private String password;
        private String confirmPassword;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getConfirmPassword() { return confirmPassword; }
        public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
    }
}
