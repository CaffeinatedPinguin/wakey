package dev.wakey.checks.listing;

import java.util.UUID;

/** The last item already returned, used to resume a list ordered by name and then id. */
public record CheckPosition(String name, UUID id) {}
