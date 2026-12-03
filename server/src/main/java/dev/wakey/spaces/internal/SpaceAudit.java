package dev.wakey.spaces.internal;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditTarget;
import dev.wakey.spaces.Space;
import dev.wakey.spaces.SpaceAuditAction;
import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMemberId;
import dev.wakey.spaces.member.SpaceRole;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Appends the audit entries of the space and membership writes in the caller's transaction. */
@Component
@RequiredArgsConstructor
public class SpaceAudit {

    private static final String SPACE = "space";

    private static final String MEMBER = "space_member";

    private final AuditLog auditLog;

    public void spaceCreated(AuditActor actor, Space space, String name) {
        Map<String, Object> details = Map.of("name", name);
        AuditTarget target = new AuditTarget(SpaceAuditAction.SPACE_PUT.getCode(), SPACE, space.slug(), space.id());
        auditLog.record(AuditChange.success(target, actor, details));
    }

    public void spaceRenamed(AuditActor actor, Space before, Space after) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("oldName", before.name());
        details.put("newName", after.name());
        AuditTarget target = new AuditTarget(SpaceAuditAction.SPACE_PUT.getCode(), SPACE, after.slug(), after.id());
        auditLog.record(AuditChange.success(target, actor, details));
    }

    public void memberAdded(AuditActor actor, UUID spaceId, SpaceMember member) {
        Map<String, Object> details = memberDetails(member.issuer(), member.subject(), member.role());
        append(SpaceAuditAction.MEMBER_ADD, spaceId, actor, details);
    }

    public void memberRoleChanged(AuditActor actor, UUID spaceId, SpaceMember member, SpaceRole oldRole) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("issuer", member.issuer());
        details.put("subject", member.subject());
        details.put("oldRole", oldRole.name());
        SpaceRole newRole = member.role();
        details.put("newRole", newRole.name());
        append(SpaceAuditAction.MEMBER_ROLE, spaceId, actor, details);
    }

    public void memberRemoved(AuditActor actor, UUID spaceId, SpaceMemberId member) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("issuer", member.issuer());
        details.put("subject", member.subject());
        append(SpaceAuditAction.MEMBER_REMOVE, spaceId, actor, details);
    }

    private void append(SpaceAuditAction action, UUID spaceId, AuditActor actor, Map<String, Object> details) {
        String objectId = spaceId.toString();
        AuditTarget target = new AuditTarget(action.getCode(), MEMBER, objectId, spaceId);
        auditLog.record(AuditChange.success(target, actor, details));
    }

    private static Map<String, Object> memberDetails(String issuer, String subject, SpaceRole role) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("issuer", issuer);
        details.put("subject", subject);
        details.put("role", role.name());
        return details;
    }
}
