package com.example.homework4.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Inserts the demo users into the database on startup if they don't exist yet.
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
        createIfMissing("user@example.com", "password", Set.of("USER"));
        createIfMissing("admin@example.com", "admin", Set.of("USER", "ADMIN"));
    }

    private void createIfMissing(String email, String rawPassword, Set<String> roles) {
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            userRepository.save(new UserAccount(email, passwordEncoder.encode(rawPassword), roles));
            log.info("Created demo user {}", email);
        }
    }
}
