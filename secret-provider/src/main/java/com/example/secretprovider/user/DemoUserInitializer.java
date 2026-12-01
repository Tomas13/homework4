package com.example.secretprovider.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

import static com.example.secretprovider.user.Permission.STANDARD;

/**
 * Inserts demo users on startup if missing: two users with STANDARD
 * (can send and receive secrets) and one without any permission.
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
        createIfMissing("alice@example.com", "alice", EnumSet.of(STANDARD));
        createIfMissing("bob@example.com", "bob", EnumSet.of(STANDARD));
        createIfMissing("guest@example.com", "guest", EnumSet.noneOf(Permission.class));
    }

    private void createIfMissing(String email, String rawPassword, Set<Permission> permissions) {
        if (userRepository.findByEmailIgnoreCase(email).isEmpty()) {
            userRepository.save(new UserAccount(email, passwordEncoder.encode(rawPassword), permissions));
            log.info("Created demo user {} with permissions {}", email, permissions);
        }
    }
}
