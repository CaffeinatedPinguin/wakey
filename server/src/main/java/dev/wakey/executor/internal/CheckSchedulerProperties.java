package dev.wakey.executor.internal;

import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The scheduler switches from {@code wakey.checks.scheduler.*}. The defaults live in
 * {@code application.yml}; a missing or non-positive value stops the startup instead of silently
 * running no checks.
 */
@Validated
@ConfigurationProperties(prefix = "wakey.checks.scheduler")
record CheckSchedulerProperties(
        @Positive int parallelism, @DurationMin(millis = 1) Duration taskTerminationTimeout) {}
