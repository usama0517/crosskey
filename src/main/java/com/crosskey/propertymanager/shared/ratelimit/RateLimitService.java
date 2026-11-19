package com.crosskey.propertymanager.shared.ratelimit;


import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class RateLimitService {

    /** key → Bucket */
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    /**
     * Returns true if the request is allowed.
     *
     * @param key         unique identifier (e.g., "login:" + username)
     * @param maxAttempts number of attempts allowed in the window
     * @param windowSecs  window size in seconds
     */
    public boolean isAllowed(String key, int maxAttempts, long windowSecs) {
        Instant now = Instant.now();
        Bucket bucket = buckets.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now)) {
                return new Bucket(maxAttempts, now.plusSeconds(windowSecs));
            }
            return existing;
        });

        synchronized (bucket) {
            if (bucket.remaining <= 0) {
                log.warn("Rate limit exceeded for key={} (reset at {})", key, bucket.resetAt);
                return false;
            }
            bucket.remaining--;
            return true;
        }
    }

    /** Number of seconds until the key's window resets (0 if allowed or no bucket). */
    public long retryAfterSeconds(String key) {
        Bucket bucket = buckets.get(key);
        if (bucket == null) return 0;
        long secs = bucket.resetAt.getEpochSecond() - Instant.now().getEpochSecond();
        return Math.max(secs, 0);
    }

    /** Clean up expired buckets every 10 minutes. */
    @Scheduled(fixedDelay = 600_000)
    public void cleanup() {
        Instant now = Instant.now();
        int before = buckets.size();
        buckets.entrySet().removeIf(e -> e.getValue().isExpired(now));
        int after = buckets.size();
        if (before != after) {
            log.debug("🧹 RateLimit cleanup: {} → {} buckets", before, after);
        }
    }

    private static class Bucket {
        int remaining;
        final Instant resetAt;

        Bucket(int remaining, Instant resetAt) {
            this.remaining = remaining;
            this.resetAt = resetAt;
        }

        boolean isExpired(Instant now) {
            return now.isAfter(resetAt);
        }
    }
}