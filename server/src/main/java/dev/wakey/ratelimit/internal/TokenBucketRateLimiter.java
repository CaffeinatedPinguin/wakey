package dev.wakey.ratelimit.internal;

import dev.wakey.ratelimit.Decision;
import dev.wakey.ratelimit.RateLimit;
import dev.wakey.ratelimit.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Token bucket per key, with a least-recently-used bound on the number of keys.
 *
 * <p>Buckets live in an access-order {@link LinkedHashMap}, so a lookup marks a key as recently
 * used and evicting the eldest entry costs constant time instead of scanning the whole map. An
 * active key is therefore evicted after idle keys, not before them. The bound on memory means that
 * a key that rotates out loses its state: when it comes back it starts with a full bucket, so the
 * per-key limit is reset by eviction. That trade-off is accepted to keep the limiter bounded.
 */
final class TokenBucketRateLimiter implements RateLimiter {

    private final Map<String, Bucket> buckets = new LinkedHashMap<>(16, 0.75f, true);
    private final int maxKeys;
    private final Clock clock;

    TokenBucketRateLimiter(int maxKeys, Clock clock) {
        this.maxKeys = maxKeys;
        this.clock = clock;
    }

    @Override
    public Decision tryAcquire(String key, RateLimit limit) {
        long nowNanos = Duration.ofMillis(clock.millis()).toNanos();
        synchronized (buckets) {
            Bucket bucket = buckets.get(key);
            if (bucket == null) {
                bucket = addBucket(key, limit, nowNanos);
            }
            return bucket.tryAcquire(limit, nowNanos);
        }
    }

    private Bucket addBucket(String key, RateLimit limit, long nowNanos) {
        if (buckets.size() >= maxKeys) {
            evictLeastRecentlyUsed();
        }
        Bucket created = new Bucket(limit.capacity(), nowNanos);
        buckets.put(key, created);
        return created;
    }

    private void evictLeastRecentlyUsed() {
        Iterator<String> keys = buckets.keySet().iterator();
        if (keys.hasNext()) {
            keys.next();
            keys.remove();
        }
    }

    private static final class Bucket {

        private double tokens;
        private long lastRefillNanos;

        private Bucket(int capacity, long nowNanos) {
            this.tokens = capacity;
            this.lastRefillNanos = nowNanos;
        }

        private Decision tryAcquire(RateLimit limit, long nowNanos) {
            refill(limit, nowNanos);
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return new Decision(true, Duration.ZERO);
            }
            long retryNanos = nanosUntilNextToken(limit);
            return new Decision(false, Duration.ofNanos(retryNanos));
        }

        private void refill(RateLimit limit, long nowNanos) {
            long elapsedNanos = nowNanos - lastRefillNanos;
            if (elapsedNanos <= 0) {
                return;
            }
            double refilled = (double) elapsedNanos / limit.refillPeriod().toNanos();
            tokens = Math.min(limit.capacity(), tokens + refilled);
            lastRefillNanos = nowNanos;
        }

        private long nanosUntilNextToken(RateLimit limit) {
            double nanosNeeded = (1.0 - tokens) * limit.refillPeriod().toNanos();
            return (long) Math.ceil(nanosNeeded);
        }
    }
}
