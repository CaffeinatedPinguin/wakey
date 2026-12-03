package dev.wakey.settings.definition;

import dev.wakey.settings.plan.PlanProperties;
import dev.wakey.web.error.ApiException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/**
 * One catalog entry: its key, the descriptor fields a frontend renders, the catalog bounds, its
 * validation rule, the side of its plan bound, the instance default and an optional cross-check
 * over the effective values of a space.
 *
 * <p>Callers build an entry through the intention-named factories {@link #text}, {@link #choice} and
 * {@link #boundedInteger}; the builder keeps the call site free of the positional {@code null}s the
 * canonical constructor needs.
 */
@Slf4j
public record SettingDefinition(
        SettingKey key,
        SettingGroup group,
        SettingType type,
        @Nullable String unit,
        @Nullable List<String> options,
        @Nullable Long minimum,
        @Nullable Long maximum,
        Predicate<String> validator,
        @Nullable BoundDirection direction,
        @Nullable Function<PlanProperties, @Nullable Integer> planBound,
        Supplier<String> instanceValue,
        @Nullable Consumer<Map<SettingKey, String>> crossCheck) {

    /** A text setting: a catalogue rule, an instance default and no options or plan bound. */
    public static Builder text(SettingKey key, SettingGroup group, Predicate<String> validator) {
        return new Builder(key, group, SettingType.STRING).validator(validator);
    }

    /** A choice setting: a closed set of codes, the rule that accepts one and an instance default. */
    public static Builder choice(
            SettingKey key, SettingGroup group, List<String> options, Predicate<String> validator) {
        return new Builder(key, group, SettingType.ENUM).options(options).validator(validator);
    }

    /** A bounded integer setting: catalog bounds, an optional plan bound, default and cross-check. */
    public static Builder boundedInteger(SettingKey key, SettingGroup group) {
        return new Builder(key, group, SettingType.INTEGER);
    }

    /** Rejects a value that does not follow the catalog rule for this key. */
    public void validate(String value) {
        if (!validator.test(value)) {
            throw ApiException.invalidField(SettingError.INVALID_VALUE, "/value");
        }
    }

    /** The plan bound of this key, when the plan defines one. */
    public @Nullable Integer bound(PlanProperties plan) {
        return planBound == null ? null : planBound.apply(plan);
    }

    /** Whether a value respects the plan bound of this key; an absent bound accepts everything. */
    public boolean withinBound(PlanProperties plan, String value) {
        Integer bound = bound(plan);
        if (bound == null) {
            return true;
        }
        long parsed = type.number(value);
        return direction == BoundDirection.MIN ? parsed >= bound : parsed <= bound;
    }

    /** Rejects a value outside the plan bound, carrying the bound and the plan in the error params. */
    public void requireWithinBound(PlanProperties plan, String planName, String value) {
        Integer bound = bound(plan);
        if (bound != null && !withinBound(plan, value)) {
            log.debug("Setting {} value {} is outside the {} bound of plan {}", key.key(), value, bound, planName);
            Map<String, Object> params = Map.of("bound", bound, "planName", planName, "key", key.key());
            throw new ApiException(SettingError.OUT_OF_PLAN, params);
        }
    }

    /** The catalog minimum combined with a minimum plan bound; null when neither is set. */
    public @Nullable Long effectiveMin(PlanProperties plan) {
        Integer planBoundValue = bound(plan);
        if (planBoundValue == null || direction != BoundDirection.MIN) {
            return minimum;
        }
        long boundValue = planBoundValue;
        return minimum == null ? boundValue : Math.max(minimum, boundValue);
    }

    /** The catalog maximum combined with a maximum plan bound; null when neither is set. */
    public @Nullable Long effectiveMax(PlanProperties plan) {
        Integer planBoundValue = bound(plan);
        if (planBoundValue == null || direction != BoundDirection.MAX) {
            return maximum;
        }
        long boundValue = planBoundValue;
        return maximum == null ? boundValue : Math.min(maximum, boundValue);
    }

    /** Runs the cross-check of this key on the effective values of the space, when it has one. */
    public void crossCheck(Map<SettingKey, String> effectiveValues) {
        if (crossCheck != null) {
            crossCheck.accept(effectiveValues);
        }
    }

    /** The mutable half of the intention-named factories; {@link #build()} freezes one definition. */
    public static final class Builder {

        private final SettingKey key;

        private final SettingGroup group;

        private final SettingType type;

        private @Nullable String unit;

        private @Nullable List<String> options;

        private @Nullable Long minimum;

        private @Nullable Long maximum;

        private @Nullable Predicate<String> validator;

        private @Nullable BoundDirection direction;

        private @Nullable Function<PlanProperties, @Nullable Integer> planBound;

        private @Nullable Supplier<String> instanceValue;

        private @Nullable Consumer<Map<SettingKey, String>> crossCheck;

        private Builder(SettingKey key, SettingGroup group, SettingType type) {
            this.key = key;
            this.group = group;
            this.type = type;
        }

        public Builder unit(String unit) {
            this.unit = unit;
            return this;
        }

        public Builder options(List<String> options) {
            this.options = List.copyOf(options);
            return this;
        }

        public Builder validator(Predicate<String> validator) {
            this.validator = validator;
            return this;
        }

        public Builder minimum(long minimum) {
            this.minimum = minimum;
            return this;
        }

        public Builder maximum(long maximum) {
            this.maximum = maximum;
            return this;
        }

        /** Adds the plan bound and its direction together, so a definition never has half a bound. */
        public Builder planBound(BoundDirection direction, Function<PlanProperties, @Nullable Integer> planBound) {
            this.direction = direction;
            this.planBound = planBound;
            return this;
        }

        public Builder instanceValue(Supplier<String> instanceValue) {
            this.instanceValue = instanceValue;
            return this;
        }

        public Builder crossCheck(Consumer<Map<SettingKey, String>> crossCheck) {
            this.crossCheck = crossCheck;
            return this;
        }

        public SettingDefinition build() {
            Supplier<String> resolvedInstanceValue = Objects.requireNonNull(instanceValue);
            Predicate<String> resolvedValidator = validator == null ? rangeValidator() : validator;
            return new SettingDefinition(
                    key,
                    group,
                    type,
                    unit,
                    options,
                    minimum,
                    maximum,
                    resolvedValidator,
                    direction,
                    planBound,
                    resolvedInstanceValue,
                    crossCheck);
        }

        private Predicate<String> rangeValidator() {
            Long lower = minimum;
            Long upper = maximum;
            return value -> {
                long parsed = type.number(value);
                boolean withinLower = lower == null || parsed >= lower;
                boolean withinUpper = upper == null || parsed <= upper;
                return withinLower && withinUpper;
            };
        }
    }
}
