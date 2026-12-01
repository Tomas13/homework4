package com.example.homework4.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@RestController
public class InfoController {

    private final String applicationName;

    public InfoController(@Value("${spring.application.name}") String applicationName) {
        this.applicationName = applicationName;
    }

    @GetMapping("/info")
    public Map<String, Object> info() {
        Runtime runtime = Runtime.getRuntime();
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("application", "MVC application");
        info.put("name", applicationName);
        info.put("javaVersion", System.getProperty("java.version"));
        info.put("availableProcessors", runtime.availableProcessors());
        info.put("freeMemoryMb", runtime.freeMemory() / (1024 * 1024));
        info.put("timestamp", Instant.now().toString());
        info.put("randomNumber", ThreadLocalRandom.current().nextInt(1, 101));
        return info;
    }
}
