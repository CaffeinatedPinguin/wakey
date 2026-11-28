package dev.wakey.executor.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/**
 * Runs the checks of one scheduler cycle on the Spring-managed virtual-thread executor. The
 * semaphore bounds how many measurements run at the same time. Submission returns a future that
 * completes when all measurements finish; the cycle itself does not wait for it.
 */
@Slf4j
final class CheckSchedulerTasks {

    private final ExecutorService executor;

    private final Semaphore permits;

    CheckSchedulerTasks(int parallelism, ExecutorService executor) {
        this.executor = executor;
        this.permits = new Semaphore(parallelism);
    }

    CompletableFuture<Void> runAll(List<Runnable> work) {
        List<CompletableFuture<Void>> futures = new ArrayList<>(work.size());
        for (Runnable task : work) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> runOne(task), executor);
            CompletableFuture<Void> logged = future.whenComplete((_, error) -> logFailure(error));
            futures.add(logged);
        }
        CompletableFuture<?>[] all = futures.toArray(CompletableFuture<?>[]::new);
        return CompletableFuture.allOf(all);
    }

    private static void logFailure(@Nullable Throwable error) {
        if (error != null) {
            log.warn("Check scheduler task failed", error);
        }
    }

    private void runOne(Runnable task) {
        boolean acquired = acquire();
        if (!acquired) {
            return;
        }
        try {
            task.run();
        } finally {
            permits.release();
        }
    }

    private boolean acquire() {
        try {
            permits.acquire();
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.debug("Check scheduler task was interrupted before it started", exception);
            return false;
        }
    }
}
