package com.example.homework4.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Public endpoint: accessible without authentication (see SecurityConfig).
 */
@RestController
public class AboutController {

    private final String applicationName;

    public AboutController(@Value("${spring.application.name}") String applicationName) {
        this.applicationName = applicationName;
    }

    @GetMapping("/about")
    public Map<String, Object> about() {
        Map<String, Object> about = new LinkedHashMap<>();
        about.put("name", applicationName);
        about.put("description", "Spring Boot MVC application secured with Spring Security");
        about.put("authentication", "email + password (form login or HTTP Basic)");
        about.put("publicEndpoints", List.of("GET /about", "GET /login"));
        about.put("securedEndpoints", List.of(
                "GET / (any logged-in user)",
                "GET /info (VIEW_INFO permission)",
                "GET /admin (VIEW_ADMIN permission)"));
        return about;
    }
}
