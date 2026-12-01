package com.example.secretprovider.secret;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretServiceTest {

    private MutableClock clock;
    private SecretService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));
        service = new SecretService(clock, Duration.ofDays(7), 100);
    }

    @Test
    void idIsLongAndUrlSafe() {
        String id = service.store("my secret");

        assertThat(id).hasSize(43).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void idsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            ids.add(service.store("secret " + i));
        }

        assertThat(ids).hasSize(1000);
    }

    @Test
    void secretCanBeRevealedOnlyOnce() {
        String id = service.store("my secret");

        assertThat(service.reveal(id)).contains("my secret");
        assertThat(service.reveal(id)).isEmpty();
        assertThat(service.exists(id)).isFalse();
        assertThat(service.count()).isZero();
    }

    @Test
    void checkingExistenceDoesNotConsumeTheSecret() {
        String id = service.store("my secret");

        assertThat(service.exists(id)).isTrue();
        assertThat(service.exists(id)).isTrue();
        assertThat(service.reveal(id)).contains("my secret");
    }

    @Test
    void unknownIdRevealsNothing() {
        assertThat(service.exists("nope")).isFalse();
        assertThat(service.reveal("nope")).isEmpty();
        assertThat(service.reveal(null)).isEmpty();
    }

    @Test
    void secretsAreIndependent() {
        String first = service.store("first");
        String second = service.store("second");

        assertThat(service.reveal(first)).contains("first");
        assertThat(service.reveal(second)).contains("second");
    }

    @Test
    void textIsStoredExactly() {
        String text = "  line 1\n\tline 2 <b>&amp;</b> ünïcødé  ";
        String id = service.store(text);

        assertThat(service.reveal(id)).contains(text);
    }

    @Test
    void unreadSecretExpires() {
        String id = service.store("my secret");

        clock.advance(Duration.ofDays(7).minusSeconds(1));
        assertThat(service.exists(id)).isTrue();

        clock.advance(Duration.ofSeconds(1));
        assertThat(service.exists(id)).isFalse();
        assertThat(service.reveal(id)).isEmpty();
    }

    @Test
    void purgeRemovesOnlyExpiredSecrets() {
        service.store("old");
        clock.advance(Duration.ofDays(6));
        String fresh = service.store("fresh");
        clock.advance(Duration.ofDays(1));

        service.purgeExpired();

        assertThat(service.count()).isEqualTo(1);
        assertThat(service.reveal(fresh)).contains("fresh");
    }

    @Test
    void blankSecretIsRejected() {
        assertThatThrownBy(() -> service.store("   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.store(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tooLongSecretIsRejected() {
        service.store("x".repeat(100));

        assertThatThrownBy(() -> service.store("x".repeat(101)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100");
    }

    @Test
    void concurrentRevealsReturnTheSecretExactlyOnce() throws Exception {
        String id = service.store("race");
        int threads = 32;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Callable<Optional<String>>> tasks = IntStream.range(0, threads)
                    .<Callable<Optional<String>>>mapToObj(i -> () -> {
                        start.await();
                        return service.reveal(id);
                    })
                    .collect(Collectors.toList());
            List<Future<Optional<String>>> futures = tasks.stream().map(pool::submit).collect(Collectors.toList());
            start.countDown();

            long successes = 0;
            for (Future<Optional<String>> future : futures) {
                if (future.get().isPresent()) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    /** A clock whose time can be moved forward. */
    static final class MutableClock extends Clock {
        private volatile Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
