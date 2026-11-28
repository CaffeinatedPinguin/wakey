package dev.wakey.audit;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The object an audit entry points at: the action code and the object identity. */
public record AuditTarget(
        String action,
        String objectType,
        String objectId,
        @Nullable UUID spaceId) {}
