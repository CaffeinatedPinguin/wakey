package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.checks.CheckResult;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.ErrorCategory;
import dev.wakey.executor.internal.HttpCheckOutcome.FailureCause;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class HttpCheckOutcomeTest {

    private final HttpCheckOutcome outcome = new HttpCheckOutcome(HttpCheckFixture.mapper());

    private final HttpCheckOutcome.Start start = new HttpCheckOutcome.Start(Instant.EPOCH, System.nanoTime());

    @Test
    void everyFailureCauseMapsToItsStateAndCategory() {
        for (FailureCause cause : FailureCause.values()) {
            // when
            CheckResult result = outcome.failure(start, new HttpCheckPhases(), cause);

            // then
            assertThat(result.state()).as(cause.name()).isEqualTo(cause.state());
            assertThat(result.errorCategory()).as(cause.name()).isEqualTo(cause.category());
        }
    }

    @Test
    void aLocationFailureNeverMakesTheTargetDown() {
        // when
        CheckResult result = outcome.failure(start, new HttpCheckPhases(), FailureCause.BLOCKED_EGRESS);

        // then
        assertThat(result.state()).isEqualTo(CheckState.UNKNOWN);
        assertThat(result.errorCategory()).isEqualTo(ErrorCategory.LOCATION_NETWORK);
        assertThat(result.httpStatus()).isNull();
    }
}
