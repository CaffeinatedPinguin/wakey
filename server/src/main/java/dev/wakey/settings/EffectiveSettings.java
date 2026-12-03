package dev.wakey.settings;

import dev.wakey.settings.definition.SettingDefinition;
import dev.wakey.settings.plan.PlanProperties;
import dev.wakey.settings.plan.SpacePlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The plan and every effective setting of a space, resolved once per request. */
public record EffectiveSettings(SpacePlan plan, List<EffectiveSettingEntry> settings) {

    /** Resolves every definition against the plan and the overrides of the space. */
    public static EffectiveSettings of(
            SpacePlan plan, List<SettingDefinition> definitions, Map<String, String> overrides) {
        PlanProperties properties = plan.properties();
        List<EffectiveSettingEntry> entries = new ArrayList<>();
        for (SettingDefinition definition : definitions) {
            String key = definition.key().key();
            String override = overrides.get(key);
            EffectiveSetting setting = EffectiveSetting.resolve(definition, properties, override);
            entries.add(new EffectiveSettingEntry(definition, setting));
        }
        return new EffectiveSettings(plan, entries);
    }
}
