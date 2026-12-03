package dev.wakey.checks.web.model;

import dev.wakey.checks.listing.CheckBulkAction;

/** The bulk action as the API names it; it mirrors the domain {@link CheckBulkAction}. */
public enum BulkCheckAction {
    PAUSE,
    RESUME,
    DELETE;

    CheckBulkAction toDomain() {
        return CheckBulkAction.valueOf(name());
    }
}
