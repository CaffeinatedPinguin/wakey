package dev.wakey.settings;

import dev.wakey.settings.definition.SettingDefinition;
import dev.wakey.settings.plan.PlanProperties;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** The effective value of one setting together with the level it comes from. */
public record EffectiveSetting(String value, SettingSource source) {

    /** Resolves an override, a plan bound or the instance default into one effective value. */
    public static EffectiveSetting resolve(
            SettingDefinition definition, PlanProperties plan, @Nullable String override) {
        boolean overrideWithinBound = override != null && definition.withinBound(plan, override);
        String instanceValue = definition.instanceValue().get();
        Integer bound = definition.bound(plan);
        boolean boundApplies = bound != null && !definition.withinBound(plan, instanceValue);
        String value = overrideWithinBound
                ? Objects.requireNonNull(override)
                : boundApplies ? String.valueOf(bound) : instanceValue;
        SettingSource source =
                overrideWithinBound ? SettingSource.SPACE : boundApplies ? SettingSource.PLAN : SettingSource.INSTANCE;
        return new EffectiveSetting(value, source);
    }
}
