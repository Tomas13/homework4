package com.example.homework4.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Custom login and logout pages. Spring Security itself handles
 * POST /login (authentication) and POST /logout (see SecurityConfig).
 */
@Controller
public class LoginController {

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** Logout confirmation page; the form on it POSTs to /logout. */
    @GetMapping("/logout")
    public String logout() {
        return "logout";
    }
}
