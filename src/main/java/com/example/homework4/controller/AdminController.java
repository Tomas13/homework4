package com.example.homework4.controller;

import com.example.homework4.security.LoginAttemptService;
import com.example.homework4.security.LoginAttemptService.BlockedLogin;
import com.example.homework4.user.UserAccount;
import com.example.homework4.user.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Admin endpoints; all require the VIEW_ADMIN permission (see SecurityConfig).
 */
@RestController
public class AdminController {

    private final UserRepository userRepository;
    private final LoginAttemptService loginAttemptService;

    public AdminController(UserRepository userRepository, LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.loginAttemptService = loginAttemptService;
    }

    @GetMapping("/admin")
    public Map<String, Object> admin(Principal principal) {
        List<Map<String, Object>> users = userRepository.findAll(Sort.by("id")).stream()
                .map(AdminController::toView)
                .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("admin", principal.getName());
        response.put("userCount", users.size());
        response.put("users", users);
        return response;
    }

    /** Emails currently blocked by the brute-force protection. */
    @GetMapping("/admin/blocked")
    public Map<String, Object> blocked() {
        List<Map<String, Object>> blocked = loginAttemptService.getBlockedLogins().stream()
                .map(this::toView)
                .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("maxAttempts", loginAttemptService.getMaxAttempts());
        response.put("blockDurationMinutes", loginAttemptService.getBlockDuration().toMinutes());
        response.put("blockedCount", blocked.size());
        response.put("blocked", blocked);
        return response;
    }

    /** Exposes only safe fields; the password hash is never returned. */
    private static Map<String, Object> toView(UserAccount account) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", account.getId());
        view.put("email", account.getEmail());
        view.put("enabled", account.isEnabled());
        view.put("permissions", new TreeSet<>(account.getPermissions()));
        return view;
    }

    private Map<String, Object> toView(BlockedLogin login) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("email", login.getEmail());
        view.put("existingUser", userRepository.existsByEmailIgnoreCase(login.getEmail()));
        view.put("failedAttempts", login.getFailedAttempts());
        view.put("blockedUntil", login.getBlockedUntil().toString());
        view.put("remainingSeconds", login.getRemaining().getSeconds());
        return view;
    }
}
