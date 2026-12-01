package com.example.homework4.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

import static com.example.homework4.user.Permission.VIEW_ADMIN;
import static com.example.homework4.user.Permission.VIEW_INFO;

/**
 * Makes sure the three demo users exist on startup, each with a different
 * combination of permissions. Existing demo users keep their password but
 * get their permissions reset to the values below.
 */
@Component
public class DemoUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUserInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoUserInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensureUser("user@example.com", "password", EnumSet.of(VIEW_INFO));
        ensureUser("admin@example.com", "admin", EnumSet.of(VIEW_ADMIN));
        ensureUser("superadmin@example.com", "superadmin", EnumSet.of(VIEW_INFO, VIEW_ADMIN));
    }

    private void ensureUser(String email, String rawPassword, Set<Permission> permissions) {
        UserAccount account = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (account == null) {
            userRepository.save(new UserAccount(email, passwordEncoder.encode(rawPassword), permissions));
            log.info("Created demo user {} with permissions {}", email, permissions);
        } else if (!account.getPermissions().equals(permissions)) {
            account.setPermissions(permissions);
            userRepository.save(account);
            log.info("Updated demo user {} permissions to {}", email, permissions);
        }
    }
}
