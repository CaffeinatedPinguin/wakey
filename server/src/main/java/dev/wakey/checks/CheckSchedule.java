package dev.wakey.checks;

import dev.wakey.checks.internal.CheckStore;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The scheduling view of checks for the executor role: the checks that are due now and whether a
 * check is still active before its result is published. It delegates to the checks persistence and
 * exposes only records of the module's main package.
 */
@Component
@RequiredArgsConstructor
public class CheckSchedule {

    private final CheckStore store;

    /** The active checks whose interval has elapsed, as snapshots of the module's main package. */
    public List<Check> due(Instant now) {
        return store.dueChecks(now);
    }

    /** Tells whether the check still exists and is not paused. */
    public boolean active(UUID checkId) {
        return store.isActive(checkId);
    }
}
