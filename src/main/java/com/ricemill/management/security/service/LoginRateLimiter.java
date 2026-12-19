package com.ricemill.management.security.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCKOUT_SECONDS = 300; // 5 minutes

    private final ConcurrentHashMap<String, AttemptRecord> attempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String username) {
        AttemptRecord record = attempts.get(username);
        if (record == null) return false;
        if (record.lockedUntil != null && Instant.now().isBefore(record.lockedUntil)) {
            return true;
        }
        if (record.lockedUntil != null && Instant.now().isAfter(record.lockedUntil)) {
            attempts.remove(username);
        }
        return false;
    }

    public void recordFailure(String username) {
        attempts.compute(username, (k, v) -> {
            if (v == null) v = new AttemptRecord();
            v.failures++;
            if (v.failures >= MAX_ATTEMPTS) {
                v.lockedUntil = Instant.now().plusSeconds(LOCKOUT_SECONDS);
            }
            return v;
        });
    }

    public void recordSuccess(String username) {
        attempts.remove(username);
    }

    public int getRemainingLockoutSeconds(String username) {
        AttemptRecord record = attempts.get(username);
        if (record == null || record.lockedUntil == null) return 0;
        long remaining = record.lockedUntil.getEpochSecond() - Instant.now().getEpochSecond();
        return (int) Math.max(0, remaining);
    }

    private static class AttemptRecord {
        int failures = 0;
        Instant lockedUntil = null;
    }
}
