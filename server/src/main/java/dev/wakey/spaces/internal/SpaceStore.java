package dev.wakey.spaces.internal;

import dev.wakey.spaces.Space;
import dev.wakey.spaces.SpaceView;
import dev.wakey.spaces.member.AddMemberResult;
import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMemberId;
import dev.wakey.spaces.member.SpaceRole;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The persistence adapter of the spaces aggregate: Spring Data JDBC repositories plus the aggregate
 * template. It exposes only domain records, so the services keep the access rules and the use cases.
 */
@Component
@RequiredArgsConstructor
public class SpaceStore {

    private final SpaceRepository spaces;

    private final SpaceMemberRepository members;

    private final JdbcAggregateTemplate aggregates;

    private final Clock clock;

    public Optional<Space> findById(UUID spaceId) {
        return spaces.findById(spaceId).map(SpaceStore::toSpace);
    }

    public Optional<Space> findBySlug(String slug) {
        return spaces.findBySlug(slug).map(SpaceStore::toSpace);
    }

    public Optional<String> findSlug(UUID spaceId) {
        return findById(spaceId).map(Space::slug);
    }

    /** Locks one space row until the surrounding transaction ends; a missing row is empty. */
    public Optional<Space> lock(UUID spaceId) {
        return spaces.findForUpdateById(spaceId).map(SpaceStore::toSpace);
    }

    /** Inserts a space in its own savepoint so a duplicate slug leaves the caller's transaction usable. */
    @Transactional(propagation = Propagation.NESTED)
    public Space insert(String slug, String name) {
        Instant now = clock.instant();
        SpaceEntity entity = new SpaceEntity(UUID.randomUUID(), slug, name, null, 0L, now, now);
        return toSpace(spaces.save(entity));
    }

    public Space rename(Space existing, String name, long version) {
        SpaceEntity stored = spaces.findById(existing.id()).orElseThrow();
        SpaceEntity renamed = new SpaceEntity(
                stored.id(), stored.slug(), name, stored.planName(), version, stored.createdAt(), clock.instant());
        return toSpace(aggregates.update(renamed));
    }

    public void updatePlan(SpaceView existing, String planName) {
        SpaceEntity stored = spaces.findById(existing.id()).orElseThrow();
        SpaceEntity updated = new SpaceEntity(
                stored.id(),
                stored.slug(),
                stored.name(),
                planName,
                stored.version(),
                stored.createdAt(),
                clock.instant());
        spaces.save(updated);
    }

    public Optional<SpaceMember> findMember(UUID spaceId, SpaceMemberId member) {
        SpaceMemberKey key = new SpaceMemberKey(spaceId, member.issuer(), member.subject());
        return members.findById(key).map(SpaceStore::toMember);
    }

    public Optional<SpaceRole> findRole(UUID spaceId, SpaceMemberId member) {
        return findMember(spaceId, member).map(SpaceMember::role);
    }

    public List<SpaceView> listAll(SpaceMemberId caller, String cursor, int rowLimit, boolean admin) {
        List<SpaceEntity> page = spaces.findBySlugGreaterThanOrderBySlug(cursor, Limit.of(rowLimit));
        if (page.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = new ArrayList<>(page.size());
        for (SpaceEntity space : page) {
            ids.add(space.id());
        }
        Map<UUID, SpaceMemberEntity> memberships = membershipsOf(ids, caller);
        return viewsOf(page, memberships, admin);
    }

    /**
     * Lists a member's spaces in two queries per page: it loads all memberships of the one user
     * (that user's spaces are few) and then pages the spaces by slug.
     */
    public List<SpaceView> listForMember(SpaceMemberId caller, String cursor, int rowLimit) {
        String issuer = caller.issuer();
        String subject = caller.subject();
        List<SpaceMemberEntity> memberships = members.findByKeyIssuerAndKeySubject(issuer, subject);
        if (memberships.isEmpty()) {
            return List.of();
        }
        Map<UUID, SpaceMemberEntity> bySpace = new HashMap<>();
        List<UUID> ids = new ArrayList<>(memberships.size());
        for (SpaceMemberEntity membership : memberships) {
            SpaceMemberKey key = membership.key();
            bySpace.put(key.spaceId(), membership);
            ids.add(key.spaceId());
        }
        List<SpaceEntity> page = spaces.findByIdInAndSlugGreaterThanOrderBySlug(ids, cursor, Limit.of(rowLimit));
        return viewsOf(page, bySpace, false);
    }

    /** Inserts a membership in its own savepoint so a concurrent duplicate leaves the caller's transaction usable. */
    @Transactional(propagation = Propagation.NESTED)
    public AddMemberResult addMember(UUID spaceId, SpaceMember member) {
        SpaceMemberKey key = new SpaceMemberKey(spaceId, member.issuer(), member.subject());
        aggregates.insert(new SpaceMemberEntity(key, member.role()));
        return new AddMemberResult(member, true);
    }

    /** Lists members ordered by issuer and subject, resuming after the given identity. */
    public List<SpaceMember> listMembers(UUID spaceId, SpaceMemberId after, int rowLimit) {
        List<SpaceMemberEntity> sameIssuer =
                members.findByKeySpaceIdAndKeyIssuerAndKeySubjectGreaterThanOrderByKeySubjectAsc(
                        spaceId, after.issuer(), after.subject(), Limit.of(rowLimit));
        List<SpaceMemberEntity> laterIssuers =
                members.findByKeySpaceIdAndKeyIssuerGreaterThanOrderByKeyIssuerAscKeySubjectAsc(
                        spaceId, after.issuer(), Limit.of(rowLimit));
        List<SpaceMember> page = new ArrayList<>(rowLimit);
        addMembers(page, sameIssuer, rowLimit);
        addMembers(page, laterIssuers, rowLimit);
        return page;
    }

    private static void addMembers(List<SpaceMember> target, List<SpaceMemberEntity> entities, int rowLimit) {
        for (SpaceMemberEntity entity : entities) {
            if (target.size() >= rowLimit) {
                return;
            }
            target.add(toMember(entity));
        }
    }

    public void updateRole(UUID spaceId, SpaceMember member) {
        SpaceMemberKey key = new SpaceMemberKey(spaceId, member.issuer(), member.subject());
        SpaceMemberEntity existing = members.findById(key).orElseThrow();
        SpaceRole role = member.role();
        members.save(new SpaceMemberEntity(existing.key(), role));
    }

    public boolean removeMember(UUID spaceId, SpaceMemberId member) {
        SpaceMemberKey key = new SpaceMemberKey(spaceId, member.issuer(), member.subject());
        if (members.findById(key).isEmpty()) {
            return false;
        }
        members.deleteById(key);
        return true;
    }

    public static SpaceView toView(Space space, boolean admin, @Nullable SpaceMember member) {
        @Nullable SpaceRole role = member == null ? null : member.role();
        return new SpaceView(space.id(), space.slug(), space.name(), space.planName(), space.version(), admin, role);
    }

    private static Space toSpace(SpaceEntity entity) {
        return new Space(entity.id(), entity.slug(), entity.name(), entity.planName(), entity.version());
    }

    private static SpaceMember toMember(SpaceMemberEntity entity) {
        SpaceMemberKey key = entity.key();
        return new SpaceMember(key.issuer(), key.subject(), entity.role());
    }

    private Map<UUID, SpaceMemberEntity> membershipsOf(List<UUID> spaceIds, SpaceMemberId caller) {
        String issuer = caller.issuer();
        String subject = caller.subject();
        List<SpaceMemberEntity> found = members.findByKeySpaceIdInAndKeyIssuerAndKeySubject(spaceIds, issuer, subject);
        Map<UUID, SpaceMemberEntity> memberships = new HashMap<>();
        for (SpaceMemberEntity member : found) {
            SpaceMemberKey key = member.key();
            memberships.put(key.spaceId(), member);
        }
        return memberships;
    }

    private static List<SpaceView> viewsOf(
            List<SpaceEntity> page, Map<UUID, SpaceMemberEntity> memberships, boolean admin) {
        List<SpaceView> views = new ArrayList<>(page.size());
        for (SpaceEntity entity : page) {
            Space space = toSpace(entity);
            @Nullable SpaceMemberEntity member = memberships.get(space.id());
            @Nullable SpaceMember converted = member == null ? null : toMember(member);
            views.add(toView(space, admin, converted));
        }
        return views;
    }
}
