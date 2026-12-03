package dev.wakey.settings.plan;

/** A space's plan after resolving the instance default: the name and the configured bounds. */
public record SpacePlan(String name, PlanProperties properties) {}
