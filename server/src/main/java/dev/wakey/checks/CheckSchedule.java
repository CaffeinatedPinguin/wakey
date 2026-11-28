package dev.wakey.checks;

import dev.wakey.checks.internal.CheckStore;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The scheduling view of checks for the executor role: the checks that are due now and whether a
 * check is still active before its result is published. It delegates to the checks persistence and
 * exposes only records of the module's main package.
 */
@Component
@RequiredArgsConstructor
public class CheckSchedule {

    private final CheckStore store;

    private final CheckExecutors executors;

    /**
     * The active checks of a type with an executor whose due moment passed, as snapshots of the
     * module's main package. Selecting a check moves its next due moment in the same transaction, so
     * a check is never selected twice before its interval elapses again.
     */
    @Transactional
    public List<Check> due(Instant now) {
        return store.dueChecks(now, executors.supportedTypes());
    }

    /** Tells whether the check still exists and is not paused. */
    public boolean active(UUID checkId) {
        return store.isActive(checkId);
    }
}
