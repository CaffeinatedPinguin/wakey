package dev.wakey.tokens.internal;

import dev.wakey.audit.ActorKind;
import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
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

    private final AuditLog audit;

    public void created(TokenEntity token) {
        var details = new LinkedHashMap<String, Object>();
        details.put("name", token.name());
        String scope = token.scope().name();
        details.put("scope", scope);
        AuditActor actor = AuditActor.of(token.ownerSubject(), false);
        String objectId = token.id().toString();
        AuditChange change = new AuditChange("token.create", OBJECT_TYPE, objectId, token.spaceId(), actor, details);
        audit.record(change);
    }

    public void revoked(UUID tokenId, UUID spaceId, String ownerSubject) {
        Map<String, Object> details = new LinkedHashMap<>();
        AuditActor actor = AuditActor.of(ownerSubject, false);
        String objectId = tokenId.toString();
        AuditChange change = new AuditChange("token.revoke", OBJECT_TYPE, objectId, spaceId, actor, details);
        audit.record(change);
    }

    public void revokedAll(UUID spaceId, String ownerIssuer, String ownerSubject, int revoked) {
        var details = new LinkedHashMap<String, Object>();
        details.put("issuer", ownerIssuer);
        details.put("subject", ownerSubject);
        details.put("revoked", revoked);
        AuditActor actor = new AuditActor(null, ActorKind.SYSTEM);
        String objectId = spaceId.toString();
        AuditChange change = new AuditChange("token.revoke_all", "space_member", objectId, spaceId, actor, details);
        audit.record(change);
    }
}
