package com.example.homework4.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Brute-force protection: after {@code maxAttempts} consecutive failed logins
 * for an email, that email is blocked for {@code blockDuration}.
 * <p>
 * Failures are counted from Spring Security's authentication events, so both
 * form login and HTTP Basic are covered. A successful login resets the counter.
 * Attempts made while blocked are rejected (LockedException) and do not extend
 * the block. Unknown emails are tracked the same way, so a block does not reveal
 * whether an account exists. State is kept in memory (per application instance).
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private final int maxAttempts;
    private final Duration blockDuration;
    private final Clock clock;
    private final ConcurrentMap<String, Attempts> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(@Value("${security.login.max-attempts:3}") int maxAttempts,
                               @Value("${security.login.block-duration:5m}") Duration blockDuration,
                               Clock clock) {
        this.maxAttempts = maxAttempts;
        this.blockDuration = blockDuration;
        this.clock = clock;
    }

    @EventListener
    public void onAuthenticationFailure(AuthenticationFailureBadCredentialsEvent event) {
        loginFailed(event.getAuthentication().getName());
    }

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        loginSucceeded(event.getAuthentication().getName());
    }

    public void loginFailed(String email) {
        Instant now = clock.instant();
        Attempts updated = attempts.compute(key(email), (key, current) -> {
            if (current != null && current.isBlocked(now)) {
                return current; // already blocked: don't extend the block
            }
            int failures = (current == null || current.isExpired(now, blockDuration)) ? 1 : current.failures + 1;
            Instant blockedUntil = failures >= maxAttempts ? now.plus(blockDuration) : null;
            return new Attempts(failures, now, blockedUntil);
        });
        if (updated.blockedUntil != null && updated.lastFailure.equals(now)) {
            log.warn("Blocking login for {} until {} after {} failed attempts", key(email), updated.blockedUntil, updated.failures);
        }
        if (attempts.size() > CLEANUP_THRESHOLD) {
            attempts.values().removeIf(a -> a.isExpired(now, blockDuration));
        }
    }

    public void loginSucceeded(String email) {
        attempts.remove(key(email));
    }

    public boolean isBlocked(String email) {
        Attempts current = attempts.get(key(email));
        return current != null && current.isBlocked(clock.instant());
    }

    /** Manually lifts a block (e.g. for an administrator or tests). */
    public void reset(String email) {
        attempts.remove(key(email));
    }

    public Duration getBlockDuration() {
        return blockDuration;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static final class Attempts {
        private final int failures;
        private final Instant lastFailure;
        private final Instant blockedUntil; // null = not blocked

        private Attempts(int failures, Instant lastFailure, Instant blockedUntil) {
            this.failures = failures;
            this.lastFailure = lastFailure;
            this.blockedUntil = blockedUntil;
        }

        boolean isBlocked(Instant now) {
            return blockedUntil != null && now.isBefore(blockedUntil);
        }

        /** A finished block, or failures older than the window, are forgotten. */
        boolean isExpired(Instant now, Duration window) {
            if (blockedUntil != null) {
                return !now.isBefore(blockedUntil);
            }
            return !now.isBefore(lastFailure.plus(window));
        }
    }
}
