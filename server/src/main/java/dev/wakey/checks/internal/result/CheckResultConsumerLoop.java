package dev.wakey.checks.internal.result;

import dev.wakey.leadership.LeaderLoop;
import dev.wakey.leadership.LeaseGrant;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Consumes result messages one batch per leader iteration. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wakey.checks.consumer.enabled", havingValue = "true")
public class CheckResultConsumerLoop implements LeaderLoop {

    static final String LEASE_NAME = "check-results-consumer";

    private final CheckResultConsumer consumer;

    @Override
    public String leaseName() {
        return LEASE_NAME;
    }

    @Override
    public void runOnce(LeaseGrant grant) {
        consumer.consumeBatch();
    }
}
