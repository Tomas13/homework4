package com.example.secretprovider.secret;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Stores secrets in memory under unguessable ids and hands each one out
 * exactly once: {@link #reveal(String)} removes the secret atomically, so
 * even concurrent requests for the same link can't both read it.
 * Unread secrets expire after {@code secret.ttl}.
 */
@Service
public class SecretService {

    /** 32 random bytes = 256 bits, encoded as 43 URL-safe characters. */
    private static final int ID_BYTES = 32;

    private final ConcurrentMap<String, StoredSecret> secrets = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
    private final Clock clock;
    private final Duration ttl;
    private final int maxLength;

    public SecretService(Clock clock,
                         @Value("${secret.ttl:7d}") Duration ttl,
                         @Value("${secret.max-length:10000}") int maxLength) {
        this.clock = clock;
        this.ttl = ttl;
        this.maxLength = maxLength;
    }

    /**
     * Stores a secret and returns its unique id.
     *
     * @throws IllegalArgumentException if the secret is blank or too long
     */
    public String store(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Secret must not be empty.");
        }
        if (text.length() > maxLength) {
            throw new IllegalArgumentException("Secret must be at most " + maxLength + " characters.");
        }
        StoredSecret secret = new StoredSecret(text, clock.instant().plus(ttl));
        String id;
        do {
            id = newId();
        } while (secrets.putIfAbsent(id, secret) != null); // practically never loops
        return id;
    }

    /** Whether an unread, unexpired secret exists for this id. Does not consume it. */
    public boolean exists(String id) {
        StoredSecret secret = id == null ? null : secrets.get(id);
        if (secret == null) {
            return false;
        }
        if (secret.isExpired(clock.instant())) {
            secrets.remove(id, secret);
            return false;
        }
        return true;
    }

    /** Returns the secret and deletes it; empty if already read, expired or unknown. */
    public Optional<String> reveal(String id) {
        StoredSecret secret = id == null ? null : secrets.remove(id);
        if (secret == null || secret.isExpired(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(secret.text);
    }

    /** Periodically drops expired, never-read secrets. */
    @Scheduled(fixedDelayString = "${secret.purge-interval-ms:60000}")
    public void purgeExpired() {
        Instant now = clock.instant();
        secrets.values().removeIf(secret -> secret.isExpired(now));
    }

    public int count() {
        return secrets.size();
    }

    public int getMaxLength() {
        return maxLength;
    }

    public Duration getTtl() {
        return ttl;
    }

    private String newId() {
        byte[] bytes = new byte[ID_BYTES];
        random.nextBytes(bytes);
        return encoder.encodeToString(bytes);
    }

    private static final class StoredSecret {
        private final String text;
        private final Instant expiresAt;

        private StoredSecret(String text, Instant expiresAt) {
            this.text = text;
            this.expiresAt = expiresAt;
        }

        boolean isExpired(Instant now) {
            return !now.isBefore(expiresAt);
        }
    }
}
