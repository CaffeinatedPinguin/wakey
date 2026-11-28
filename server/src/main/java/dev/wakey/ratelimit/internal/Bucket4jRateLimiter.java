package dev.wakey.ratelimit.internal;

import com.github.benmanes.caffeine.cache.Caffeine;
import dev.wakey.ratelimit.Decision;
import dev.wakey.ratelimit.RateLimit;
import dev.wakey.ratelimit.RateLimiter;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.caffeine.Bucket4jCaffeine;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import java.time.Clock;
import java.time.Duration;

/**
 * A Bucket4j token bucket per key, kept in a bounded Caffeine cache.
 *
 * <p>Each key's bucket is configured for the limit passed by the caller. The limit is part of the
 * cache key, so a plan change immediately applies to an existing client: the next call configures a
 * bucket for the new shape instead of reusing a bucket created for the old one. Entries idle longer
 * than the time a bucket needs to refill are evicted, and the cache never remembers more than
 * {@code wakey.rate-limit.max-keys} of them.
 */
final class Bucket4jRateLimiter implements RateLimiter {

    private static final char KEY_SEPARATOR = '|';

    private final ProxyManager<String> buckets;

    Bucket4jRateLimiter(int maxKeys, Clock clock) {
        // Maintenance runs on the calling thread, so the number of remembered keys is bounded as soon as the call
        // returns.
        Caffeine<Object, Object> cache =
                Caffeine.newBuilder().maximumSize(maxKeys).executor(Runnable::run);
        this.buckets = Bucket4jCaffeine.<String>builderFor(cache)
                .clientClock(new ClockTimeMeter(clock))
                .expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ZERO))
                .build();
    }

    @Override
    public Decision tryAcquire(String key, RateLimit limit) {
        Bucket bucket = buckets.getProxy(bucketKey(key, limit), () -> configuration(limit));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return new Decision(true, Duration.ZERO);
        }
        long waitNanos = probe.getNanosToWaitForRefill();
        return new Decision(false, Duration.ofNanos(waitNanos));
    }

    private static String bucketKey(String key, RateLimit limit) {
        return key
                + KEY_SEPARATOR
                + limit.capacity()
                + KEY_SEPARATOR
                + limit.refillPeriod().toNanos();
    }

    private static BucketConfiguration configuration(RateLimit limit) {
        Bandwidth bandwidth = Bandwidth.builder()
                .capacity(limit.capacity())
                .refillGreedy(1, limit.refillPeriod())
                .build();
        return BucketConfiguration.builder().addLimit(bandwidth).build();
    }

    private record ClockTimeMeter(Clock clock) implements TimeMeter {

        @Override
        public long currentTimeNanos() {
            long millis = clock.millis();
            return Duration.ofMillis(millis).toNanos();
        }

        @Override
        public boolean isWallClockBased() {
            return true;
        }
    }
}
