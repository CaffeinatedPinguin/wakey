package dev.wakey.security.auditlog;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditOutcome;
import dev.wakey.audit.AuditSource;
import dev.wakey.security.apitoken.ApiTokenAuthentication;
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
public final class RequestAudit {

    private static final String REQUEST_OBJECT_TYPE = "request";

    private final AuditLog auditLog;

    void denied(String reason) {
        record(reason, actor());
    }

    void deniedAsSystem(String reason) {
        record(reason, AuditActor.SYSTEM);
    }

    private void record(String reason, AuditActor actor) {
        AuditChange change = new AuditChange(
                SecurityAuditAction.ACCESS_DENIED.getCode(), REQUEST_OBJECT_TYPE, reason, null, actor, Map.of());
        try {
            auditLog.recordSecurityEvent(change, AuditOutcome.DENIED, AuditSource.API);
        } catch (NestedRuntimeException exception) {
            log.warn("Could not record the audit event of a rejected request", exception);
        }
    }

    private static AuditActor actor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return AuditActor.SYSTEM;
        }
        boolean token = authentication instanceof ApiTokenAuthentication;
        return AuditActor.of(authentication.getName(), token);
    }
}
