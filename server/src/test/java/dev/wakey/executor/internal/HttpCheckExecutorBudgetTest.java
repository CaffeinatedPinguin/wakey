package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.checks.CheckResult;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.ErrorCategory;
import java.io.IOException;
import java.net.InetAddress;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class HttpCheckExecutorBudgetTest {

    private static final Duration PAST_BUDGET = Duration.ofMillis(1_100);

    @Test
    void anExhaustedBudgetKeepsTheLastAddressFailure() throws IOException {
        // given
        int port = HttpCheckFixture.unusedPort();
        InetAddress refused = InetAddress.ofLiteral("127.0.0.2");
        HttpCheckEnvironment environment = new HttpCheckEnvironment(
                addresses -> true,
                (host, timeout) -> List.of(HttpCheckFixture.LOOPBACK, refused),
                HttpCheckFixture.sslContext(),
                pinned -> {
                    sleepPastBudget();
                    return new HttpPinnedAddressResolverGroup(pinned);
                });
        HttpCheckExecutor executor = HttpCheckFixture.executor(environment);

        // when
        CheckResult result = executor.execute(HttpCheckFixture.check(port, 1));

        // then
        assertThat(result.state()).isEqualTo(CheckState.DOWN);
        assertThat(result.errorCategory()).isEqualTo(ErrorCategory.TARGET_DOWN);
    }

    private static void sleepPastBudget() {
        try {
            Thread.sleep(PAST_BUDGET);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while consuming the check budget", exception);
        }
    }
}
