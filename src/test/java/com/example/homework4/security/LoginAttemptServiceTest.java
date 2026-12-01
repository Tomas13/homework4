package com.example.homework4.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for the blocking rules, using a controllable clock. */
class LoginAttemptServiceTest {

    private static final String EMAIL = "victim@example.com";

    private MutableClock clock;
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));
        service = new LoginAttemptService(3, Duration.ofMinutes(5), clock);
    }

    @Test
    void twoFailuresDoNotBlock() {
        service.loginFailed(EMAIL);
        service.loginFailed(EMAIL);

        assertThat(service.isBlocked(EMAIL)).isFalse();
    }

    @Test
    void thirdFailureBlocksTheEmail() {
        fail(3);

        assertThat(service.isBlocked(EMAIL)).isTrue();
    }

    @Test
    void blockLastsFiveMinutes() {
        fail(3);

        clock.advance(Duration.ofMinutes(5).minusSeconds(1));
        assertThat(service.isBlocked(EMAIL)).isTrue();

        clock.advance(Duration.ofSeconds(1));
        assertThat(service.isBlocked(EMAIL)).isFalse();
    }

    @Test
    void afterBlockExpiresCounterStartsFromZero() {
        fail(3);
        clock.advance(Duration.ofMinutes(5));

        fail(2);
        assertThat(service.isBlocked(EMAIL)).isFalse();

        fail(1);
        assertThat(service.isBlocked(EMAIL)).isTrue();
    }

    @Test
    void failuresWhileBlockedDoNotExtendTheBlock() {
        fail(3);
        clock.advance(Duration.ofMinutes(4));
        fail(5);

        clock.advance(Duration.ofMinutes(1));
        assertThat(service.isBlocked(EMAIL)).isFalse();
    }

    @Test
    void successfulLoginResetsTheCounter() {
        fail(2);
        service.loginSucceeded(EMAIL);
        fail(2);

        assertThat(service.isBlocked(EMAIL)).isFalse();
    }

    @Test
    void oldFailuresAreForgotten() {
        fail(2);
        clock.advance(Duration.ofMinutes(5));
        fail(1);

        assertThat(service.isBlocked(EMAIL)).isFalse();
    }

    @Test
    void emailIsCaseInsensitive() {
        service.loginFailed("Victim@Example.com");
        service.loginFailed("VICTIM@EXAMPLE.COM");
        service.loginFailed(" victim@example.com ");

        assertThat(service.isBlocked(EMAIL)).isTrue();
    }

    @Test
    void blockIsPerEmail() {
        fail(3);

        assertThat(service.isBlocked("someone.else@example.com")).isFalse();
    }

    @Test
    void resetLiftsTheBlock() {
        fail(3);
        service.reset(EMAIL);

        assertThat(service.isBlocked(EMAIL)).isFalse();
    }

    @Test
    void blockedLoginsListsOnlyCurrentlyBlockedEmails() {
        fail(3);
        clock.advance(Duration.ofMinutes(1));
        service.loginFailed("other@example.com");
        service.loginFailed("other@example.com");
        service.loginFailed("other@example.com");
        service.loginFailed("not-blocked@example.com");

        assertThat(service.getBlockedLogins())
                .extracting(LoginAttemptService.BlockedLogin::getEmail)
                .containsExactly(EMAIL, "other@example.com"); // soonest-to-expire first

        LoginAttemptService.BlockedLogin first = service.getBlockedLogins().get(0);
        assertThat(first.getFailedAttempts()).isEqualTo(3);
        assertThat(first.getBlockedUntil()).isEqualTo(Instant.parse("2026-12-02T10:05:00Z"));
        assertThat(first.getRemaining()).isEqualTo(Duration.ofMinutes(4));

        clock.advance(Duration.ofMinutes(4));
        assertThat(service.getBlockedLogins())
                .extracting(LoginAttemptService.BlockedLogin::getEmail)
                .containsExactly("other@example.com");
    }

    private void fail(int times) {
        for (int i = 0; i < times; i++) {
            service.loginFailed(EMAIL);
        }
    }
}
