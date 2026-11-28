package dev.wakey.settings;

/** One catalog definition together with the effective value of the space. */
public record EffectiveSettingEntry(SettingDefinition definition, EffectiveSetting setting) {}
