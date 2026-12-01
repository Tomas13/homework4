package com.example.secretprovider.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Custom login and logout pages. Spring Security handles POST /login and
 * POST /logout itself (see SecurityConfig).
 */
@Controller
public class LoginController {

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** Logout confirmation page; its form POSTs to /logout. */
    @GetMapping("/logout")
    public String logout() {
        return "logout";
    }
}
