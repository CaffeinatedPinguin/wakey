package dev.wakey.ratelimit;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;

/** A token bucket shape: a burst of {@code capacity} tokens, one refilled every {@code refillPeriod}. */
public record RateLimit(
        @Positive int capacity,
        @NotNull @DurationMin(nanos = 1) Duration refillPeriod) {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    /** One token every {@code 60 / requestsPerMinute} seconds, so the bucket refills a minute's budget. */
    public static RateLimit perMinute(int requestsPerMinute) {
        return new RateLimit(requestsPerMinute, MINUTE.dividedBy(requestsPerMinute));
    }
}
