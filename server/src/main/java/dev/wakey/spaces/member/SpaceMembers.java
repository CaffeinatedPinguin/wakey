package dev.wakey.spaces.member;

import dev.wakey.audit.AuditActor;
import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.SpaceView;
import dev.wakey.spaces.internal.SpaceAudit;
import dev.wakey.spaces.internal.SpaceStore;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

/**
 * The membership use cases. The access rule is applied by the HTTP resolver, which passes the
 * already resolved {@link SpaceView}; this class owns membership changes and publishes the events
 * that remove the affected sessions and tokens in the same transaction.
 */
@Slf4j
@Validated
@Service
@RequiredArgsConstructor
public class SpaceMembers {

    private final SpaceStore store;

    private final ApplicationEventPublisher events;

    private final SpaceAudit audit;

    /**
     * Adds a member to a resolved space and reports whether it was created; an existing membership
     * keeps its role. The insert runs in a savepoint, so a concurrent duplicate only reads the row.
     */
    @Transactional
    public AddMemberResult addMember(SpaceView space, @Valid SpaceMember member, AuditActor auditActor) {
        AddMemberResult result;
        try {
            result = store.addMember(space.id(), member);
        } catch (DuplicateKeyException exception) {
            log.debug("Membership of subject {} already exists", member.subject(), exception);
            SpaceMemberId key = new SpaceMemberId(member.issuer(), member.subject());
            SpaceRole role = store.findRole(space.id(), key).orElseThrow();
            SpaceMember stored = new SpaceMember(member.issuer(), member.subject(), role);
            result = new AddMemberResult(stored, false);
        }
        SpaceMember stored = result.member();
        if (result.created()) {
            audit.memberAdded(auditActor, space.id(), stored);
        }
        log.info(
                "Member {} (issuer {}) in space {} has role {} (created: {}) by {} (admin: {})",
                stored.subject(),
                stored.issuer(),
                space.id(),
                stored.role(),
                result.created(),
                auditActor.subject(),
                space.admin());
        return result;
    }

    /** Lists the members of a resolved space, ordered by issuer and subject. */
    public List<SpaceMember> listMembers(SpaceView space, SpaceMemberId after, int limit) {
        var members = store.listMembers(space.id(), after, limit);
        log.debug("Listed {} members in space {} with limit {}", members.size(), space.id(), limit);
        return members;
    }

    /** Changes a member's role and ends that user's sessions when the role really changes. */
    @Transactional
    public void changeRole(SpaceView space, @Valid SpaceMember member, AuditActor auditActor) {
        SpaceMemberId target = new SpaceMemberId(member.issuer(), member.subject());
        var current = store.findRole(space.id(), target);
        SpaceRole currentRole = current.orElseThrow(SpaceService::notFound);
        if (currentRole != member.role()) {
            store.updateRole(space.id(), member);
            var spaceId = space.id();
            String issuer = member.issuer();
            String subject = member.subject();
            events.publishEvent(new SpaceMemberRoleChanged(spaceId, issuer, subject));
            audit.memberRoleChanged(auditActor, spaceId, member, currentRole);
            log.info(
                    "Changed role of member {} (issuer {}) in space {} from {} to {} by {} (admin: {})",
                    subject,
                    issuer,
                    spaceId,
                    currentRole,
                    member.role(),
                    auditActor.subject(),
                    space.admin());
        }
    }

    /** Removes a member and publishes the event that ends that user's sessions and tokens. */
    @Transactional
    public void removeMember(SpaceView space, @Valid SpaceMemberId member, AuditActor auditActor) {
        if (!store.removeMember(space.id(), member)) {
            throw SpaceService.notFound();
        }
        var spaceId = space.id();
        String issuer = member.issuer();
        String subject = member.subject();
        events.publishEvent(new SpaceMemberRemoved(spaceId, issuer, subject));
        audit.memberRemoved(auditActor, spaceId, member);
        log.info(
                "Removed member {} (issuer {}) from space {} by {} (admin: {})",
                subject,
                issuer,
                spaceId,
                auditActor.subject(),
                space.admin());
    }
}
