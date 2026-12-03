package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.wakey.checks.CheckState;
import dev.wakey.checks.execution.CheckResult;
import dev.wakey.checks.execution.ErrorCategory;
import dev.wakey.executor.internal.HttpCheckFailure.FailureCause;
import java.net.InetAddress;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class HttpCheckExecutorBudgetTest {

    private static final Duration PAST_BUDGET = Duration.ofMillis(1_100);

    @Test
    void anExhaustedBudgetKeepsTheLastAddressFailure() {
        // given
        InetAddress refused = InetAddress.ofLiteral("127.0.0.2");
        List<InetAddress> addresses = List.of(HttpCheckFixture.LOOPBACK, refused);
        HttpDnsLookup dnsLookup = mock(HttpDnsLookup.class);
        doReturn(addresses).when(dnsLookup).resolve(anyString(), any(Duration.class));
        HttpCheckCall call = mock(HttpCheckCall.class);
        doAnswer(invocation -> {
                    sleepPastBudget();
                    return HttpCheckCall.Outcome.failed(FailureCause.TARGET_REFUSED);
                })
                .when(call)
                .execute(any(), any(), any(Duration.class), any(HttpCheckPhases.class));
        HttpCheckExecutor executor = HttpCheckFixture.executor(HttpCheckFixture.policy(true), dnsLookup, call);

        // when
        CheckResult result = executor.execute(HttpCheckFixture.check(80, 1));

        // then
        assertThat(result.state()).isEqualTo(CheckState.DOWN);
        assertThat(result.errorCategory()).isEqualTo(ErrorCategory.TARGET_DOWN);
        verify(call, times(1)).execute(any(), any(), any(Duration.class), any(HttpCheckPhases.class));
    }

    @Test
    void aLookupThatSpendsTheBudgetIsALocationError() {
        // given
        InetAddress refused = InetAddress.ofLiteral("127.0.0.2");
        List<InetAddress> addresses = List.of(HttpCheckFixture.LOOPBACK, refused);
        HttpDnsLookup dnsLookup = mock(HttpDnsLookup.class);
        doAnswer(invocation -> {
                    sleepPastBudget();
                    return addresses;
                })
                .when(dnsLookup)
                .resolve(anyString(), any(Duration.class));
        HttpCheckExecutor executor =
                HttpCheckFixture.executor(HttpCheckFixture.policy(true), dnsLookup, HttpCheckFixture.sslContext());

        // when
        CheckResult result = executor.execute(HttpCheckFixture.check(80, 1));

        // then
        assertThat(result.state()).isEqualTo(CheckState.UNKNOWN);
        assertThat(result.errorCategory()).isEqualTo(ErrorCategory.LOCATION_NETWORK);
    }

    private static void sleepPastBudget() {
        try {
            Thread.sleep(PAST_BUDGET.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while consuming the check budget", exception);
        }
    }
}
