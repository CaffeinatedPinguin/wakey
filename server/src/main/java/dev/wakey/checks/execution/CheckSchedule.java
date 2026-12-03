package dev.wakey.checks.execution;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckType;
import dev.wakey.checks.internal.CheckStore;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The scheduling view of checks for the executor role: the checks that are due now, whether a check
 * is still active before its result is published, and the executor of a check type. It delegates to
 * the checks persistence and exposes only records of the module's main package.
 */
@Component
@RequiredArgsConstructor
public class CheckSchedule {

    private final CheckStore store;

    private final List<CheckExecutor> executors;

    /**
     * The active checks of a type with an executor whose due moment passed, as snapshots of the
     * module's main package. Selecting a check moves its next due moment in the same transaction, so
     * a check is never selected twice before its interval elapses again.
     */
    @Transactional
    public List<Check> due(Instant now) {
        return store.dueChecks(now, supportedTypes());
    }

    /** Tells whether the check still exists and is not paused. */
    public boolean active(UUID checkId) {
        return store.isActive(checkId);
    }

    /** The types that have an executor; a check of another type is never selected. */
    public Set<CheckType> supportedTypes() {
        return executors.stream().map(CheckExecutor::type).collect(Collectors.toUnmodifiableSet());
    }

    /** Returns the executor of the type or fails loudly when no bean handles it. */
    public CheckExecutor executorFor(CheckType type) {
        return executors.stream()
                .filter(executor -> executor.type() == type)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No CheckExecutor registered for " + type));
    }
}
