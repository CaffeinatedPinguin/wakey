package dev.wakey.security;

import dev.wakey.audit.ActorKind;
import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditOutcome;
import dev.wakey.audit.AuditSecurityEvent;
import dev.wakey.audit.AuditSource;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedRuntimeException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Audits a rejected request from its authentication. A failed audit write is logged and never
 * changes the response of the rejection.
 */
@Slf4j
@Component
@RequiredArgsConstructor
final class RequestAudit {

    private static final String REQUEST_OBJECT_TYPE = "request";

    private final AuditLog auditLog;

    void denied(String reason) {
        record(reason, actor());
    }

    void deniedAsSystem(String reason) {
        record(reason, new AuditActor(null, ActorKind.SYSTEM));
    }

    private void record(String reason, AuditActor actor) {
        AuditSecurityEvent event = new AuditSecurityEvent(
                "access.denied",
                REQUEST_OBJECT_TYPE,
                reason,
                AuditOutcome.DENIED,
                AuditSource.API,
                actor,
                null,
                Map.of());
        try {
            auditLog.recordSecurityEvent(event);
        } catch (NestedRuntimeException exception) {
            log.warn("Could not record the audit event of a rejected request", exception);
        }
    }

    private static AuditActor actor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return new AuditActor(null, ActorKind.SYSTEM);
        }
        boolean token = authentication instanceof ApiTokenAuthentication;
        return AuditActor.of(authentication.getName(), token);
    }
}
