package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.checks.CheckState;
import dev.wakey.checks.execution.ErrorCategory;
import dev.wakey.executor.internal.HttpCheckFailure.FailureCause;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class HttpCheckFailureCauseTest {

    @Test
    void locationFailuresNeverMakeTheTargetDown() {
        // given
        List<FailureCause> locationFailures = List.of(
                FailureCause.BLOCKED_EGRESS,
                FailureCause.DNS_FAILURE,
                FailureCause.BUDGET_EXHAUSTED,
                FailureCause.LOCAL_NETWORK_ERROR);

        // when
        for (FailureCause cause : locationFailures) {
            // then
            assertThat(cause.state()).as(cause.name()).isEqualTo(CheckState.UNKNOWN);
            assertThat(cause.category()).as(cause.name()).isEqualTo(ErrorCategory.LOCATION_NETWORK);
        }
    }

    @Test
    void onlyAConnectionRefusalMovesToTheNextAddress() {
        // when
        List<FailureCause> advancing = Arrays.stream(FailureCause.values())
                .filter(FailureCause::tryNextAddress)
                .toList();

        // then
        assertThat(advancing).containsExactly(FailureCause.TARGET_REFUSED);
    }
}
