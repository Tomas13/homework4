package com.example.homework4.controller;

import com.example.homework4.security.LoginAttemptService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Custom login and logout pages. Spring Security itself handles
 * POST /login (authentication) and POST /logout (see SecurityConfig).
 */
@Controller
public class LoginController {

    private final LoginAttemptService loginAttemptService;

    public LoginController(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("lockMinutes", loginAttemptService.getBlockDuration().toMinutes());
        model.addAttribute("maxAttempts", loginAttemptService.getMaxAttempts());
        return "login";
    }

    /** Logout confirmation page; the form on it POSTs to /logout. */
    @GetMapping("/logout")
    public String logout() {
        return "logout";
    }
}
