package dev.wakey.executor.internal;

import dev.wakey.checks.Check;
import dev.wakey.checks.execution.CheckResult;
import dev.wakey.checks.execution.CheckResults;
import dev.wakey.checks.execution.CheckSchedule;
import dev.wakey.leadership.LeaderLease;
import dev.wakey.leadership.LeaseGrant;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs the checks that are due at the cycle moment through the executor of their type on bounded
 * virtual threads and publishes every produced result in its own short transaction. The cycle does
 * not wait for the measurements; the next due moment of a selected check stops the next cycle from
 * selecting it again. A result is published only while the granting leader still holds its lease.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class CheckScheduler {

    private final CheckSchedule schedule;

    private final CheckResults results;

    private final PlatformTransactionManager transactions;

    private final TaskExecutor checkExecutor;

    private final Semaphore checkPermits;

    private final Clock clock;

    private final LeaderLease lease;

    CompletableFuture<Void> runCycle(LeaseGrant grant) {
        Instant now = clock.instant();
        List<Check> due = schedule.due(now);
        if (!due.isEmpty()) {
            log.debug("Scheduler cycle selected {} due checks", due.size());
        }
        List<CompletableFuture<Void>> futures = new ArrayList<>(due.size());
        for (Check check : due) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> runOne(check, grant), checkExecutor);
            futures.add(future.whenComplete((_, error) -> logFailure(error)));
        }
        CompletableFuture<?>[] all = futures.toArray(CompletableFuture<?>[]::new);
        return CompletableFuture.allOf(all);
    }

    private void runOne(Check check, LeaseGrant grant) {
        if (!acquire()) {
            return;
        }
        try {
            execute(check, grant);
        } finally {
            checkPermits.release();
        }
    }

    private boolean acquire() {
        try {
            checkPermits.acquire();
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.debug("Check scheduler task was interrupted before it started", exception);
            return false;
        }
    }

    private static void logFailure(@Nullable Throwable error) {
        if (error != null) {
            log.warn("Check scheduler task failed", error);
        }
    }

    private void execute(Check check, LeaseGrant grant) {
        log.debug("Starting check {}", check.id());
        long startedNanos = System.nanoTime();
        try {
            CheckResult result = schedule.executorFor(check.type()).execute(check);
            long durationMillis = (System.nanoTime() - startedNanos) / 1_000_000L;
            log.debug("Finished check {} with state {} in {} ms", check.id(), result.state(), durationMillis);
            publish(check, result, grant);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            log.warn("Check {} failed before it produced a result", check.id(), exception);
        }
    }

    private void publish(Check check, CheckResult result, LeaseGrant grant) {
        TransactionTemplate template = new TransactionTemplate(transactions);
        template.executeWithoutResult(status -> {
            if (!lease.holds(grant.name(), grant.fencingToken())) {
                log.info("Dropping the result of check {}: lease {} was lost", check.id(), grant.name());
                return;
            }
            boolean active = schedule.active(check.id());
            if (active) {
                results.publish(check.id(), check.spaceId(), result);
            } else {
                log.debug("Skipping the result of check {}: it was deleted or paused", check.id());
            }
        });
    }
}
