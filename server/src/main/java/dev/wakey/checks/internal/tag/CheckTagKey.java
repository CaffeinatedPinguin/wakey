package dev.wakey.checks.internal.tag;

import java.util.UUID;

/** The composite key of a check tag row. */
public record CheckTagKey(UUID checkId, String tag) {}
