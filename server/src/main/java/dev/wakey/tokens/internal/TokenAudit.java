package dev.wakey.tokens.internal;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditTarget;
import dev.wakey.tokens.TokenAuditAction;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Appends the audit entries of the token writes in the caller's transaction. */
@Component
@RequiredArgsConstructor
public class TokenAudit {

    private static final String OBJECT_TYPE = "api_token";

    private static final String MEMBER_OBJECT_TYPE = "space_member";

    private final AuditLog audit;

    public void created(TokenEntity token) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", token.name());
        String scope = token.scope().name();
        details.put("scope", scope);
        AuditActor actor = AuditActor.of(token.ownerSubject(), false);
        String objectId = token.id().toString();
        AuditTarget target = new AuditTarget(TokenAuditAction.CREATE.getCode(), OBJECT_TYPE, objectId, token.spaceId());
        audit.record(AuditChange.success(target, actor, details));
    }

    public void revoked(UUID tokenId, UUID spaceId, String ownerSubject) {
        AuditActor actor = AuditActor.of(ownerSubject, false);
        String objectId = tokenId.toString();
        AuditTarget target = new AuditTarget(TokenAuditAction.REVOKE.getCode(), OBJECT_TYPE, objectId, spaceId);
        AuditChange change = AuditChange.success(target, actor, Map.of());
        audit.record(change);
    }

    public void revokedAll(UUID spaceId, String ownerIssuer, String ownerSubject, int revoked) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("issuer", ownerIssuer);
        details.put("subject", ownerSubject);
        details.put("revoked", revoked);
        String objectId = spaceId.toString();
        AuditTarget target =
                new AuditTarget(TokenAuditAction.REVOKE_ALL.getCode(), MEMBER_OBJECT_TYPE, objectId, spaceId);
        audit.record(AuditChange.success(target, AuditActor.SYSTEM, details));
    }
}
