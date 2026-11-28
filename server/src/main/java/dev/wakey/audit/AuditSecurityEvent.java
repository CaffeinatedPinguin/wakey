package dev.wakey.audit;

import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One security event to append to the audit log. The details are a plain map that the audit log
 * serializes once, so callers never build JSON text themselves.
 */
public record AuditSecurityEvent(
        String action,
        String objectType,
        String objectId,
        AuditOutcome outcome,
        AuditSource source,
        AuditActor actor,
        @Nullable UUID spaceId,
        Map<String, ?> details) {}
