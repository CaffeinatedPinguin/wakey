package dev.wakey.leadership;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.NestedRuntimeException;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

/**
 * The one parent of every {@link LeaderLoop}. It runs each loop on a virtual thread from the
 * Spring-managed executor, renews the lease every third of its TTL, stops calling {@code runOnce}
 * after losing the lease, and releases the leases when the application closes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class LeaderLoopRunner implements SmartLifecycle {

    private static final long TICK_MILLIS = 500L;

    private final LeaderLease lease;

    private final LeadershipProperties properties;

    private final List<LeaderLoop> loops;

    private final TaskExecutor leaderLoopExecutor;

    private final Clock clock;

    private final Map<String, LoopLeadership> leadership = new ConcurrentHashMap<>();

    private final Map<String, Thread> threads = new ConcurrentHashMap<>();

    private volatile boolean running;

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        log.info("Starting the leader loop runner for {} loop(s)", loops.size());
        for (LeaderLoop loop : loops) {
            leaderLoopExecutor.execute(() -> runLoop(loop));
        }
    }

    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        log.info("Stopping the leader loop runner");
        List<Thread> loopThreads = List.copyOf(threads.values());
        for (Thread thread : loopThreads) {
            thread.interrupt();
        }
        awaitLoopThreads(loopThreads);
        for (LeaderLoop loop : loops) {
            lease.release(loop.leaseName());
        }
        leadership.clear();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /**
     * Runs one iteration of the loop: renews the lease when its interval passed, and calls
     * {@code runOnce} only while this instance is the leader. A failing step is logged and does not
     * end the loop.
     *
     * @return whether {@code runOnce} was called
     */
    public boolean runOnce(LeaderLoop loop) {
        String name = loop.leaseName();
        LoopLeadership state = leadership.computeIfAbsent(name, _ -> new LoopLeadership());
        Instant now = clock.instant();
        @Nullable LeaseGrant grant = state.isRenewalDue(now, renewInterval()) ? renew(name, state, now) : state.grant;
        if (grant == null) {
            return false;
        }
        try {
            loop.runOnce(grant);
        } catch (NestedRuntimeException
                | IllegalStateException
                | IllegalArgumentException
                | NoSuchElementException exception) {
            handleFailure(name, state, exception);
        }
        return true;
    }

    private void runLoop(LeaderLoop loop) {
        String name = loop.leaseName();
        Thread.currentThread().setName(name);
        threads.put(name, Thread.currentThread());
        try {
            while (running && !Thread.currentThread().isInterrupted()) {
                runOnce(loop);
                pause(name);
            }
        } finally {
            threads.remove(name, Thread.currentThread());
            restart(loop, name);
        }
    }

    /**
     * An unexpected failure ends the loop thread; because only the application shutdown may stop a
     * loop, the runner starts it again on a fresh thread after a short pause.
     */
    private void restart(LeaderLoop loop, String name) {
        if (!running) {
            return;
        }
        log.error("Leader loop {} ended unexpectedly; restarting it", name);
        pause(name);
        if (running) {
            leaderLoopExecutor.execute(() -> runLoop(loop));
        }
    }

    private void awaitLoopThreads(List<Thread> loopThreads) {
        long limitMillis = renewInterval().toMillis();
        for (Thread thread : loopThreads) {
            if (!awaitLoopThread(thread, limitMillis)) {
                return;
            }
        }
    }

    private boolean awaitLoopThread(Thread thread, long limitMillis) {
        try {
            thread.join(limitMillis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while waiting for leader loop {} to stop", thread.getName(), exception);
            return false;
        }
        if (thread.isAlive()) {
            log.warn(
                    "Leader loop {} did not stop within {} ms; releasing its lease anyway",
                    thread.getName(),
                    limitMillis);
        }
        return true;
    }

    private void pause(String name) {
        try {
            Thread.sleep(TICK_MILLIS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.debug("Leader loop {} was interrupted while waiting", name, exception);
        }
    }

    private @Nullable LeaseGrant renew(String name, LoopLeadership state, Instant now) {
        boolean wasLeader = state.grant != null;
        state.lastRenewal = now;
        try {
            @Nullable LeaseGrant acquired = lease.acquireOrRenew(name).orElse(null);
            state.grant = acquired;
            logRoleChange(name, wasLeader, acquired != null);
            return acquired;
        } catch (NestedRuntimeException
                | IllegalStateException
                | IllegalArgumentException
                | NoSuchElementException exception) {
            state.grant = null;
            if (wasLeader) {
                log.info("Lost leader lease {}", name);
            }
            handleFailure(name, state, exception);
            return null;
        }
    }

    private void logRoleChange(String name, boolean wasLeader, boolean leader) {
        if (leader && !wasLeader) {
            log.info("Acquired leader lease {}", name);
        } else if (!leader && wasLeader) {
            log.info("Lost leader lease {}", name);
        }
    }

    private void handleFailure(String name, LoopLeadership state, RuntimeException exception) {
        String failure = exception.getClass().getName();
        if (failure.equals(state.lastFailure)) {
            log.warn("Leader loop {} still fails with {}", name, failure);
        } else {
            log.warn("Leader loop {} failed; the loop keeps running", name, exception);
            state.lastFailure = failure;
        }
    }

    private Duration renewInterval() {
        return properties.ttl().dividedBy(3);
    }

    private static final class LoopLeadership {

        private @Nullable LeaseGrant grant;

        private @Nullable Instant lastRenewal;

        private @Nullable String lastFailure;

        boolean isRenewalDue(Instant now, Duration interval) {
            Instant renewedAt = lastRenewal;
            return renewedAt == null || !now.isBefore(renewedAt.plus(interval));
        }
    }
}
