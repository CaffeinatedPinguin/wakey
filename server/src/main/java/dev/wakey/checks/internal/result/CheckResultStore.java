package dev.wakey.checks.internal.result;

import dev.wakey.checks.CheckState;
import dev.wakey.checks.domain.CheckStatePolicy;
import dev.wakey.checks.execution.CheckResult;
import dev.wakey.checks.execution.ErrorCategory;
import dev.wakey.checks.internal.CheckEntity;
import dev.wakey.checks.internal.CheckRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/** The persistence adapter of the append-only results, the state row and the state intervals. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CheckResultStore {

    private final CheckResultRepository results;

    private final CheckRepository checks;

    private final CheckStateIntervalRepository intervals;

    private final JdbcAggregateOperations aggregates;

    /**
     * Appends one result and copies the state of the newest result (by {@code checked_at} and
     * {@code id}) to the check row. The check row is locked first, so results that arrive from
     * several locations at the same time are written one after another and an older result can
     * never overwrite the state of a newer one. A missing check returns false, because a result of
     * a check deleted after publication must not block the consumer.
     */
    public boolean record(UUID checkId, CheckResult result, boolean needsConfigurationReview) {
        @Nullable CheckEntity check = checks.findForUpdateById(checkId).orElse(null);
        if (check == null) {
            return false;
        }
        CheckResultEntity entity = CheckResultEntity.from(checkId, result);
        aggregates.insert(entity);
        CheckResultEntity newest = newest(checkId);
        updateState(check, newest, needsConfigurationReview);
        return true;
    }

    public Optional<CheckResult> latest(UUID checkId) {
        Optional<CheckResultEntity> found = results.findFirstByCheckIdOrderByCheckedAtDescIdDesc(checkId);
        return found.map(CheckResultEntity::toResult);
    }

    public List<CheckResult> recent(UUID checkId, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        List<CheckResultEntity> rows = results.findByCheckIdOrderByCheckedAtDescIdDesc(checkId, Limit.of(limit));
        return rows.stream().map(CheckResultEntity::toResult).toList();
    }

    /**
     * A result is successful when the measurement itself worked; the policy names the categories
     * that prove it, while a result without an error category always proves it.
     */
    public boolean hasSuccessfulResult(UUID checkId) {
        Set<ErrorCategory> successfulCategories = CheckStatePolicy.successfulCategories();
        return results.existsByCheckIdAndErrorCategoryIsNull(checkId)
                || results.existsByCheckIdAndErrorCategoryIn(checkId, successfulCategories);
    }

    /** The checks among the given ids that have no successful result yet. */
    public Set<UUID> needsConfigurationReview(Collection<UUID> checkIds) {
        if (checkIds.isEmpty()) {
            return Set.of();
        }
        List<CheckStateEntity> rows = aggregates.findAllById(checkIds, CheckStateEntity.class);
        Set<UUID> needsReview = new HashSet<>();
        for (CheckStateEntity row : rows) {
            if (row.needsConfigurationReview()) {
                needsReview.add(row.id());
            }
        }
        return Set.copyOf(needsReview);
    }

    private CheckResultEntity newest(UUID checkId) {
        return results.findFirstByCheckIdOrderByCheckedAtDescIdDesc(checkId).orElseThrow();
    }

    private void updateState(CheckEntity check, CheckResultEntity newest, boolean needsConfigurationReview) {
        CheckState next = newest.state();
        Instant at = newest.checkedAt();
        Optional<CheckStateIntervalEntity> open =
                intervals.findFirstByCheckIdAndEndedAtIsNullOrderByStartedAtDesc(check.id());
        if (open.isEmpty() || open.get().state() != next) {
            open.ifPresent(interval -> aggregates.update(interval.endedAt(at)));
            CheckStateIntervalEntity interval = CheckStateIntervalEntity.open(check.id(), check.spaceId(), next, at);
            aggregates.insert(interval);
        }
        aggregates.update(new CheckStateEntity(check.id(), next, needsConfigurationReview));
        if (check.lastState() != next) {
            log.info(
                    "Check {} in space {} changed state {} -> {}",
                    check.id(),
                    check.spaceId(),
                    check.lastState(),
                    next);
        }
    }
}
