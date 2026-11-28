package dev.wakey.checks.internal;

import dev.wakey.checks.CheckState;
import dev.wakey.checks.CheckType;
import dev.wakey.checks.PausedReason;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Selects the due checks of the supported types and moves their schedule column with Spring Data
 * criteria, never SQL. Kept apart from the list queries, so each adapter has one responsibility.
 */
@Component
@RequiredArgsConstructor
class CheckDueQueries {

    private final JdbcAggregateOperations aggregates;

    /**
     * Selects the due checks in one criteria query and, in the same transaction, moves their next
     * due moment by one interval. A due moment far in the past falls back to one interval from now,
     * so a late cycle never creates a burst of catch-up runs.
     */
    List<CheckEntity> due(Instant now, Set<CheckType> types, int limit) {
        if (types.isEmpty() || limit <= 0) {
            return List.of();
        }
        List<DueCheck> rows = find(dueQuery(now, types, limit));
        List<CheckEntity> entities = new ArrayList<>(rows.size());
        Set<CheckTag> noTags = Set.of();
        for (DueCheck row : rows) {
            Instant nextDueAt = row.advancedNextDue(now);
            aggregates.update(new CheckDueUpdate(row.id(), nextDueAt));
            entities.add(row.toEntity(noTags));
        }
        return List.copyOf(entities);
    }

    /** Writes only the next due moment, so other writers of the check row keep the other columns. */
    void nextDue(UUID checkId, Instant nextDueAt) {
        aggregates.update(new CheckDueUpdate(checkId, nextDueAt));
    }

    private List<DueCheck> find(Query query) {
        List<DueCheck> rows = new ArrayList<>();
        Iterable<DueCheck> found = aggregates.findAll(query, DueCheck.class);
        found.forEach(rows::add);
        return rows;
    }

    private static Query dueQuery(Instant now, Set<CheckType> types, int limit) {
        Criteria withoutDue = Criteria.where("nextDueAt").isNull();
        Criteria pastDue = Criteria.where("nextDueAt").lessThanOrEquals(now);
        Criteria dueAt = withoutDue.or(pastDue);
        Criteria criteria =
                Criteria.where("paused").is(false).and(dueAt).and("type").in(types);
        return Query.query(criteria).limit(limit);
    }

    /** A due check with its schedule column; reads no tags, so the selection stays one query. */
    @Table("check")
    record DueCheck(
            @Id UUID id,
            UUID spaceId,
            String name,
            CheckType type,
            String target,
            int intervalSeconds,
            int timeoutSeconds,
            int retries,
            @Nullable String groupName,
            @Nullable String description,
            @Nullable String runbookUrl,
            boolean paused,
            @Nullable PausedReason pausedReason,
            CheckState lastState,
            long version,
            Instant createdAt,
            Instant updatedAt,
            @Nullable Instant nextDueAt) {

        Instant advancedNextDue(Instant now) {
            Instant base = nextDueAt == null ? now : nextDueAt;
            Instant next = base.plusSeconds(intervalSeconds);
            return next.isAfter(now) ? next : now.plusSeconds(intervalSeconds);
        }

        CheckEntity toEntity(Set<CheckTag> tags) {
            return new CheckEntity(
                    id,
                    spaceId,
                    name,
                    type,
                    target,
                    intervalSeconds,
                    timeoutSeconds,
                    retries,
                    groupName,
                    description,
                    runbookUrl,
                    paused,
                    pausedReason,
                    tags,
                    lastState,
                    version,
                    createdAt,
                    updatedAt);
        }
    }

    /** Writes only the schedule column of a check row. */
    @Table("check")
    record CheckDueUpdate(@Id UUID id, Instant nextDueAt) {}
}
