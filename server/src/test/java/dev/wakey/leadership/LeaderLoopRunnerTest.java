package dev.wakey.leadership;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.testsupport.TestClock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.transaction.CannotCreateTransactionException;

class LeaderLoopRunnerTest {

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    private static final Duration TTL = Duration.ofSeconds(90);

    private static final Duration TICK = Duration.ofMillis(20);

    private final TestClock clock = new TestClock();

    private final LeadershipProperties properties = new LeadershipProperties("holder", TTL, TICK);

    private ThreadPoolTaskScheduler scheduler;

    private ExecutorService helpers;

    @BeforeEach
    void setUp() {
        scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("leader-test-");
        scheduler.initialize();
        helpers = Executors.newVirtualThreadPerTaskExecutor();
    }

    @AfterEach
    void tearDown() {
        helpers.shutdownNow();
        scheduler.shutdown();
    }

    @Test
    void theRenewIntervalFollowsTheTtl() {
        // given
        Optional<LeaseGrant> leaseGrant = Optional.of(grant());
        CountingLease lease = new CountingLease(leaseGrant);
        CountingLoop loop = new CountingLoop("check-scheduler");
        LeaderLoopRunner runner = runner(lease, loop);
        clock.pinAt(START);

        // when
        runner.runOnce(loop);
        clock.pinAt(START.plusSeconds(29));
        runner.runOnce(loop);
        int callsBeforeRenewal = lease.calls();
        clock.pinAt(START.plusSeconds(30));
        runner.runOnce(loop);

        // then
        assertThat(callsBeforeRenewal).isEqualTo(1);
        assertThat(lease.calls()).isEqualTo(2);
        assertThat(loop.runs()).isEqualTo(3);
    }

    @Test
    void aFollowerTriesTheLeaseOncePerRenewInterval() {
        // given
        CountingLease lease = new CountingLease(Optional.empty());
        CountingLoop loop = new CountingLoop("check-scheduler");
        LeaderLoopRunner runner = runner(lease, loop);
        clock.pinAt(START);

        // when
        runner.runOnce(loop);
        clock.pinAt(START.plusSeconds(29));
        runner.runOnce(loop);
        int callsBeforeRenewal = lease.calls();
        clock.pinAt(START.plusSeconds(30));
        runner.runOnce(loop);

        // then
        assertThat(callsBeforeRenewal).isEqualTo(1);
        assertThat(lease.calls()).isEqualTo(2);
        assertThat(loop.runs()).isZero();
    }

    @Test
    void aDatabaseFailureDoesNotStopTheLoop() {
        // given
        AtomicInteger runs = new AtomicInteger();
        LeaderLoop loop = new LeaderLoop() {
            @Override
            public String leaseName() {
                return "check-scheduler";
            }

            @Override
            public void runOnce(LeaseGrant grant) {
                if (runs.incrementAndGet() == 1) {
                    throw new CannotCreateTransactionException("database is down");
                }
            }
        };
        Optional<LeaseGrant> leaseGrant = Optional.of(grant());
        CountingLease lease = new CountingLease(leaseGrant);
        LeaderLoopRunner runner = runner(lease, loop);
        clock.pinAt(START);

        // when
        runner.runOnce(loop);
        runner.runOnce(loop);

        // then
        assertThat(runs).hasValue(2);
    }

    @Test
    void anUnexpectedFailureDoesNotStopTheScheduledLoop() throws Exception {
        // given
        CountDownLatch secondRun = new CountDownLatch(1);
        AtomicInteger runs = new AtomicInteger();
        LeaderLoop loop = new LeaderLoop() {
            @Override
            public String leaseName() {
                return "check-scheduler";
            }

            @Override
            public void runOnce(LeaseGrant grant) {
                if (runs.incrementAndGet() == 1) {
                    throw new NullPointerException("unexpected");
                }
                secondRun.countDown();
            }
        };
        LeaseGrant leaseGrant = grant();
        CountingLease lease = new CountingLease(Optional.of(leaseGrant));
        clock.pinAt(START);
        LeaderLoopRunner runner = new LeaderLoopRunner(lease, properties, List.of(loop), scheduler, clock);
        try {
            // when
            runner.start();
            boolean calledAgain = secondRun.await(10, TimeUnit.SECONDS);

            // then
            assertThat(calledAgain).isTrue();
            assertThat(runs.get()).isGreaterThanOrEqualTo(2);
        } finally {
            runner.stop();
        }
    }

    @Test
    void stopWaitsForTheRunningStepBeforeReleasingTheLease() throws Exception {
        // given
        CountDownLatch stepStarted = new CountDownLatch(1);
        CountDownLatch stepInterrupted = new CountDownLatch(1);
        CountDownLatch finishStep = new CountDownLatch(1);
        AtomicBoolean stepFinished = new AtomicBoolean();
        RecordingLease lease = new RecordingLease(stepFinished);
        LeaderLoop loop = new LeaderLoop() {
            @Override
            public String leaseName() {
                return "check-scheduler";
            }

            @Override
            public void runOnce(LeaseGrant grant) {
                stepStarted.countDown();
                while (finishStep.getCount() > 0) {
                    try {
                        finishStep.await();
                    } catch (InterruptedException exception) {
                        stepInterrupted.countDown();
                    }
                }
                stepFinished.set(true);
            }
        };
        clock.pinAt(START);
        LeaderLoopRunner runner = new LeaderLoopRunner(lease, properties, List.of(loop), scheduler, clock);
        runner.start();
        assertThat(stepStarted.await(10, TimeUnit.SECONDS)).isTrue();

        // when
        Future<?> stopper = helpers.submit((Runnable) runner::stop);
        assertThat(stepInterrupted.await(10, TimeUnit.SECONDS)).isTrue();
        long releasesWhileRunning = lease.releases();
        finishStep.countDown();
        stopper.get(10, TimeUnit.SECONDS);

        // then
        assertThat(releasesWhileRunning).isZero();
        assertThat(lease.releasedAfterStepFinished()).isTrue();
    }

    private LeaderLoopRunner runner(LeaderLease lease, LeaderLoop loop) {
        List<LeaderLoop> loops = List.of(loop);
        return new LeaderLoopRunner(lease, properties, loops, scheduler, clock);
    }

    private static LeaseGrant grant() {
        return new LeaseGrant("check-scheduler", "holder", 1L, OffsetDateTime.parse("2026-01-01T00:00:30Z"));
    }

    private static final class CountingLease implements LeaderLease {

        private final Optional<LeaseGrant> grant;

        private final AtomicInteger calls = new AtomicInteger();

        CountingLease(Optional<LeaseGrant> grant) {
            this.grant = grant;
        }

        @Override
        public Optional<LeaseGrant> acquireOrRenew(String name) {
            calls.incrementAndGet();
            return grant;
        }

        @Override
        public void release(String name) {}

        @Override
        public boolean holds(String name, long token) {
            return grant.isPresent();
        }

        int calls() {
            return calls.get();
        }
    }

    private static final class RecordingLease implements LeaderLease {

        private final AtomicBoolean stepFinished;

        private final AtomicInteger releases = new AtomicInteger();

        private final AtomicBoolean releasedAfterStepFinished = new AtomicBoolean();

        RecordingLease(AtomicBoolean stepFinished) {
            this.stepFinished = stepFinished;
        }

        @Override
        public Optional<LeaseGrant> acquireOrRenew(String name) {
            return Optional.of(grant());
        }

        @Override
        public void release(String name) {
            releases.incrementAndGet();
            releasedAfterStepFinished.set(stepFinished.get());
        }

        @Override
        public boolean holds(String name, long token) {
            return true;
        }

        int releases() {
            return releases.get();
        }

        boolean releasedAfterStepFinished() {
            return releasedAfterStepFinished.get();
        }
    }

    private static final class CountingLoop implements LeaderLoop {

        private final String leaseName;

        private final AtomicInteger runs = new AtomicInteger();

        CountingLoop(String leaseName) {
            this.leaseName = leaseName;
        }

        @Override
        public String leaseName() {
            return leaseName;
        }

        @Override
        public void runOnce(LeaseGrant grant) {
            runs.incrementAndGet();
        }

        int runs() {
            return runs.get();
        }
    }
}
