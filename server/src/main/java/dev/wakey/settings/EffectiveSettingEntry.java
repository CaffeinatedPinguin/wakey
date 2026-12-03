package dev.wakey.settings;

import dev.wakey.settings.definition.SettingDefinition;

/** One catalog definition together with the effective value of the space. */
public record EffectiveSettingEntry(SettingDefinition definition, EffectiveSetting setting) {}
