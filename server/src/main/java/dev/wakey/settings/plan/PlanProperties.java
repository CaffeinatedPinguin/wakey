package dev.wakey.settings.plan;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.bind.Name;

/**
 * One configured plan. The external keys are {@code wakey.plans.<name>.*}; the bound keys also
 * provide the plan value for their setting, while {@code max-checks} and
 * {@code api-requests-per-minute} stay plan fields only.
 */
public record PlanProperties(
        @Name("default") boolean defaultPlan,
        @Positive @Nullable Integer minInterval,
        @Positive @Nullable Integer maxTimeout,
        @PositiveOrZero @Nullable Integer maxRetries,
        @Positive @Nullable Integer maxChecks,
        @Positive @Nullable Integer apiRequestsPerMinute) {}
