package dev.wakey.checks.limits;

import dev.wakey.checks.CheckError;
import dev.wakey.settings.definition.BoundDirection;
import dev.wakey.settings.definition.SettingDefinition;
import dev.wakey.settings.definition.SettingDefinitionProvider;
import dev.wakey.settings.definition.SettingGroup;
import dev.wakey.settings.definition.SettingKey;
import dev.wakey.settings.definition.SettingType;
import dev.wakey.settings.plan.PlanProperties;
import dev.wakey.web.error.ApiException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The check settings and their rules; the checks module owns the settings a check reads. */
@Component
@RequiredArgsConstructor
public class CheckSettingDefinitions implements SettingDefinitionProvider {

    private static final String SECONDS = "s";

    private final CheckDefaultsProperties defaults;

    @Override
    public List<SettingDefinition> definitions() {
        return List.of(intervalDefinition(), timeoutDefinition(), retriesDefinition());
    }

    private SettingDefinition intervalDefinition() {
        return SettingDefinition.boundedInteger(CheckSettingKeys.INTERVAL, SettingGroup.DEFAULTS)
                .unit(SECONDS)
                .minimum(CheckLimits.MIN_INTERVAL_SECONDS)
                .planBound(BoundDirection.MIN, PlanProperties::minInterval)
                .instanceValue(this::intervalValue)
                .crossCheck(CheckSettingDefinitions::timeoutWithinInterval)
                .build();
    }

    private SettingDefinition timeoutDefinition() {
        return SettingDefinition.boundedInteger(CheckSettingKeys.TIMEOUT, SettingGroup.DEFAULTS)
                .unit(SECONDS)
                .minimum(CheckLimits.MIN_TIMEOUT_SECONDS)
                .planBound(BoundDirection.MAX, PlanProperties::maxTimeout)
                .instanceValue(this::timeoutValue)
                .crossCheck(CheckSettingDefinitions::timeoutWithinInterval)
                .build();
    }

    private SettingDefinition retriesDefinition() {
        return SettingDefinition.boundedInteger(CheckSettingKeys.RETRIES, SettingGroup.DEFAULTS)
                .minimum(CheckLimits.MIN_RETRIES)
                .maximum(CheckLimits.MAX_RETRIES)
                .planBound(BoundDirection.MAX, PlanProperties::maxRetries)
                .instanceValue(this::retriesValue)
                .build();
    }

    private String intervalValue() {
        return String.valueOf(defaults.interval());
    }

    private String timeoutValue() {
        return String.valueOf(defaults.timeout());
    }

    private String retriesValue() {
        return String.valueOf(defaults.retries());
    }

    private static void timeoutWithinInterval(Map<SettingKey, String> values) {
        String timeoutValue = Objects.requireNonNull(values.get(CheckSettingKeys.TIMEOUT));
        String intervalValue = Objects.requireNonNull(values.get(CheckSettingKeys.INTERVAL));
        long timeout = SettingType.INTEGER.number(timeoutValue);
        long interval = SettingType.INTEGER.number(intervalValue);
        if (!CheckLimits.timeoutWithinInterval(timeout, interval)) {
            throw ApiException.invalidField(CheckError.TIMEOUT_EXCEEDS_INTERVAL, "/value");
        }
    }
}
