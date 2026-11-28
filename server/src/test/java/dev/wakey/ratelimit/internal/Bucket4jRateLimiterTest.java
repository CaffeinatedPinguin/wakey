package dev.wakey.ratelimit.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.ratelimit.Decision;
import dev.wakey.ratelimit.RateLimit;
import dev.wakey.ratelimit.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class Bucket4jRateLimiterTest {

    private static final RateLimit LIMIT = new RateLimit(2, Duration.ofSeconds(2));

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    private final MutableClock clock = new MutableClock(START);

    private final RateLimiter limiter = new Bucket4jRateLimiter(10_000, clock);

    @Test
    void aBurstUpToCapacityIsAllowed() {
        // when
        Decision first = limiter.tryAcquire("client", LIMIT);
        Decision second = limiter.tryAcquire("client", LIMIT);
        Decision third = limiter.tryAcquire("client", LIMIT);

        // then
        assertThat(first.allowed()).isTrue();
        assertThat(first.retryAfter()).isZero();
        assertThat(second.allowed()).isTrue();
        assertThat(third.allowed()).isFalse();
    }

    @Test
    void aRefusalCarriesTheTimeToTheNextToken() {
        // given
        limiter.tryAcquire("client", LIMIT);
        limiter.tryAcquire("client", LIMIT);

        // when
        Decision denied = limiter.tryAcquire("client", LIMIT);

        // then
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfter()).isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void aBucketRefillsAfterTime() {
        // given
        limiter.tryAcquire("client", LIMIT);
        limiter.tryAcquire("client", LIMIT);

        // when
        clock.advance(Duration.ofSeconds(2));
        Decision afterRefill = limiter.tryAcquire("client", LIMIT);

        // then
        assertThat(afterRefill.allowed()).isTrue();
    }

    @Test
    void separateKeysHaveSeparateLimits() {
        // given
        limiter.tryAcquire("client-a", LIMIT);
        limiter.tryAcquire("client-a", LIMIT);

        // when
        Decision otherClient = limiter.tryAcquire("client-b", LIMIT);
        Decision drainedClient = limiter.tryAcquire("client-a", LIMIT);

        // then
        assertThat(otherClient.allowed()).isTrue();
        assertThat(drainedClient.allowed()).isFalse();
    }

    @Test
    void theNumberOfKeysIsBounded() {
        // given a limiter that remembers a single key, and one key already drained
        RateLimit oneToken = new RateLimit(1, Duration.ofSeconds(1));
        RateLimiter bounded = new Bucket4jRateLimiter(1, clock);
        Decision firstAttempt = bounded.tryAcquire("first", oneToken);
        Decision firstRepeat = bounded.tryAcquire("first", oneToken);
        assertThat(firstAttempt.allowed()).isTrue();
        assertThat(firstRepeat.allowed()).isFalse();

        // when a second key arrives and is drained as well, one of the two keys must lose its state
        Decision secondAttempt = bounded.tryAcquire("second", oneToken);
        Decision secondAgain = bounded.tryAcquire("second", oneToken);
        Decision firstAgain = bounded.tryAcquire("first", oneToken);

        // then the limiter cannot remember both keys at once
        boolean stateLost = secondAgain.allowed() || firstAgain.allowed();
        assertThat(secondAttempt.allowed()).isTrue();
        assertThat(stateLost).isTrue();
    }

    @Test
    void aPlanChangeAppliesToAnExistingBucket() {
        // given a client drained under the old plan
        RateLimit small = new RateLimit(2, Duration.ofSeconds(1));
        limiter.tryAcquire("plan", small);
        limiter.tryAcquire("plan", small);
        Decision deniedByOldPlan = limiter.tryAcquire("plan", small);
        assertThat(deniedByOldPlan.allowed()).isFalse();

        // when the plan raises the limit of the same client
        RateLimit large = new RateLimit(4, Duration.ofSeconds(1));
        for (int attempt = 0; attempt < 4; attempt++) {
            Decision allowedByNewPlan = limiter.tryAcquire("plan", large);
            assertThat(allowedByNewPlan.allowed()).isTrue();
        }
        Decision deniedByNewPlan = limiter.tryAcquire("plan", large);

        // then the new limit is in force
        assertThat(deniedByNewPlan.allowed()).isFalse();
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
