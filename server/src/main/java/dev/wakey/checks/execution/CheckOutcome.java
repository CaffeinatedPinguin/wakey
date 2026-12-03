package dev.wakey.checks.execution;

import dev.wakey.checks.CheckState;

/** The effective state of a check and whether it still needs a configuration review. */
public record CheckOutcome(CheckState state, boolean needsConfigurationReview) {}
