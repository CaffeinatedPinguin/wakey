package dev.wakey.executor.internal;

import dev.wakey.leadership.LeaderLoop;
import dev.wakey.leadership.LeaseGrant;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Runs one scheduler cycle per leader iteration. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wakey.checks.scheduler.enabled", havingValue = "true")
class CheckSchedulerLoop implements LeaderLoop {

    static final String LEASE_NAME = "check-scheduler";

    private final CheckScheduler scheduler;

    @Override
    public String leaseName() {
        return LEASE_NAME;
    }

    @Override
    public void runOnce(LeaseGrant grant) {
        scheduler.runCycle(grant);
    }
}
