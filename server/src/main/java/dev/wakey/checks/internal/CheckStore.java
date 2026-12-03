package dev.wakey.checks.internal;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckDraft;
import dev.wakey.checks.CheckType;
import dev.wakey.checks.PausedReason;
import dev.wakey.checks.execution.CheckResult;
import dev.wakey.checks.internal.result.CheckResultStore;
import dev.wakey.checks.listing.CheckFilter;
import dev.wakey.checks.listing.CheckPosition;
import dev.wakey.checks.listing.StateCounts;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import jakarta.validation.constraints.Positive;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/** The persistence adapter of the check aggregate: Spring Data JDBC repositories and criteria. */
@Component
@EnableConfigurationProperties(CheckStore.DueLimitProperties.class)
@RequiredArgsConstructor
public class CheckStore {

    private final CheckRepository checks;

    private final CheckQueries queries;

    private final CheckDueQueries dueQueries;

    private final CheckResultStore results;

    private final Clock clock;

    private final DueLimitProperties dueLimit;

    public Check get(UUID spaceId, UUID id) {
        return CheckMapper.toCheck(requiredEntity(spaceId, id));
    }

    public List<Check> list(UUID spaceId, CheckFilter filter, @Nullable CheckPosition after, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return queries.list(spaceId, filter, after, limit);
    }

    public StateCounts counts(UUID spaceId, CheckFilter filter) {
        return queries.counts(spaceId, filter);
    }

    public Optional<CheckResult> latest(UUID checkId) {
        return results.latest(checkId);
    }

    /**
     * The active checks of the supported types whose due moment passed. Selecting them in the
     * queries adapter moves the next due moment in the same transaction, so the next cycle cannot
     * select a check whose result is still on its way.
     */
    public List<CheckEntity> due(Instant now, Set<CheckType> types) {
        return dueQueries.due(now, types, dueLimit.batchSize());
    }

    /** The due checks as public snapshots, so the executor role sees only the module's main package. */
    public List<Check> dueChecks(Instant now, Set<CheckType> types) {
        List<CheckEntity> entities = due(now, types);
        List<Check> checks = new ArrayList<>(entities.size());
        for (CheckEntity entity : entities) {
            checks.add(CheckMapper.toCheck(entity));
        }
        return checks;
    }

    /** Tells whether the check still exists and is not paused. */
    public boolean isActive(UUID id) {
        return checks.existsByIdAndPausedFalse(id);
    }

    public List<CheckEntity> targets(UUID spaceId, @Nullable List<UUID> ids, @Nullable CheckFilter filter) {
        if (ids != null) {
            List<UUID> distinct = ids.stream().distinct().toList();
            return queries.entities(spaceId, distinct);
        }
        return queries.entities(spaceId, filter == null ? CheckFilter.all() : filter);
    }

    public long count(UUID spaceId) {
        return checks.countBySpaceId(spaceId);
    }

    public Check insert(UUID spaceId, CheckDraft draft) {
        UUID id = UUID.randomUUID();
        var now = clock.instant();
        checks.save(CheckEntity.created(id, spaceId, draft, now));
        Instant nextDueAt = now.plusSeconds(draft.intervalSeconds());
        dueQueries.nextDue(id, nextDueAt);
        return get(spaceId, id);
    }

    public Check update(Check existing, CheckDraft changes, long expectedVersion) {
        var now = clock.instant();
        CheckEntity updated = CheckEntity.updated(existing, changes, expectedVersion, now);
        Instant nextDueAt = now.plusSeconds(changes.intervalSeconds());
        checks.save(updated);
        dueQueries.nextDue(existing.id(), nextDueAt);
        return get(existing.spaceId(), existing.id());
    }

    /** Pauses the supplied entities with one batched write and returns how many really changed. */
    public int pauseAll(List<CheckEntity> targets, PausedReason reason) {
        var now = clock.instant();
        List<CheckEntity> changed = new ArrayList<>(targets.size());
        for (CheckEntity target : targets) {
            boolean unchanged = target.paused() && target.pausedReason() == reason;
            if (!unchanged) {
                changed.add(target.paused(reason, now));
            }
        }
        checks.saveAll(changed);
        return changed.size();
    }

    /** Resumes the supplied entities with one batched write and returns how many really changed. */
    public int resumeAll(List<CheckEntity> targets) {
        var now = clock.instant();
        List<CheckEntity> changed = new ArrayList<>(targets.size());
        for (CheckEntity target : targets) {
            if (target.paused()) {
                changed.add(target.resumed(now));
            }
        }
        checks.saveAll(changed);
        return changed.size();
    }

    /** Deletes the supplied entities by id in one statement; tags and results go through the foreign keys. */
    public int deleteAll(List<CheckEntity> targets) {
        List<UUID> ids = new ArrayList<>(targets.size());
        for (CheckEntity target : targets) {
            ids.add(target.id());
        }
        queries.deleteByIds(ids);
        return ids.size();
    }

    public boolean pause(UUID spaceId, UUID id, PausedReason reason) {
        CheckEntity existing = requiredEntity(spaceId, id);
        return pauseAll(List.of(existing), reason) > 0;
    }

    public boolean resume(UUID spaceId, UUID id) {
        CheckEntity existing = requiredEntity(spaceId, id);
        return resumeAll(List.of(existing)) > 0;
    }

    public Check delete(UUID spaceId, UUID id) {
        CheckEntity existing = requiredEntity(spaceId, id);
        checks.delete(existing);
        return CheckMapper.toCheck(existing);
    }

    private CheckEntity requiredEntity(UUID spaceId, UUID id) {
        return checks.findByIdAndSpaceId(id, spaceId).orElseThrow(() -> new ApiException(CommonError.NOT_FOUND));
    }

    /** The due-check batch from {@code wakey.checks.scheduler.batch-size}. */
    @Validated
    @ConfigurationProperties(prefix = "wakey.checks.scheduler")
    public record DueLimitProperties(@Positive int batchSize) {}
}
