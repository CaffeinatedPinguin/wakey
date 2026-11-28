package dev.wakey.leadership;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.NestedRuntimeException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

/**
 * The one parent of every {@link LeaderLoop}. The Spring scheduler runs each loop with a fixed
 * delay, the runner renews the lease every third of its TTL, stops calling {@code runOnce} after
 * losing the lease, and releases the leases after the current step when the application closes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class LeaderLoopRunner implements SmartLifecycle {

    private final LeaderLease lease;

    private final LeadershipProperties properties;

    private final List<LeaderLoop> loops;

    private final TaskScheduler scheduler;

    private final Clock clock;

    private final Map<String, LoopLeadership> leadership = new ConcurrentHashMap<>();

    private final Map<String, ScheduledFuture<?>> schedules = new ConcurrentHashMap<>();

    private volatile boolean running;

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        log.info("Starting the leader loop runner for {} loop(s)", loops.size());
        Instant now = clock.instant();
        for (LeaderLoop loop : loops) {
            ScheduledFuture<?> schedule =
                    scheduler.scheduleWithFixedDelay(() -> runScheduled(loop), now, properties.tick());
            schedules.put(loop.leaseName(), schedule);
        }
    }

    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        log.info("Stopping the leader loop runner");
        List<ScheduledFuture<?>> loopSchedules = List.copyOf(schedules.values());
        schedules.clear();
        for (ScheduledFuture<?> schedule : loopSchedules) {
            schedule.cancel(true);
        }
        for (LeaderLoop loop : loops) {
            awaitCurrentStep(loop);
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
        synchronized (state) {
            Instant now = clock.instant();
            @Nullable
            LeaseGrant grant = state.isRenewalDue(now, renewInterval()) ? renew(name, state, now) : state.grant;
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
    }

    private void runScheduled(LeaderLoop loop) {
        if (running) {
            runOnce(loop);
        }
    }

    /**
     * Waits for the step that the cancellation may have interrupted, so the lease is released only
     * after the current step finished.
     */
    private void awaitCurrentStep(LeaderLoop loop) {
        LoopLeadership state = leadership.get(loop.leaseName());
        if (state != null) {
            synchronized (state) {
                log.debug("Leader loop {} finished its current step", loop.leaseName());
            }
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
