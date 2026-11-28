package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.checks.CheckResult;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.EgressPolicy;
import dev.wakey.checks.ErrorCategory;
import dev.wakey.testsupport.EgressTestPolicies;
import java.io.IOException;
import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.Test;

class HttpCheckExecutorStatusTest {

    @Test
    void aSuccessfulResponseIsUp() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            HttpCheckExecutor executor = HttpCheckFixture.executor(address -> true);
            int port = server.port();

            // when
            CheckResult result = executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(result.state()).isEqualTo(CheckState.UP);
            assertThat(result.httpStatus()).isEqualTo(200);
            assertThat(result.errorCategory()).isNull();
            assertThat(result.durationMs()).isNotNull();
        }
    }

    @Test
    void aServerErrorIsDown() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(500)) {
            HttpCheckExecutor executor = HttpCheckFixture.executor(address -> true);
            int port = server.port();

            // when
            CheckResult result = executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(result.state()).isEqualTo(CheckState.DOWN);
            assertThat(result.httpStatus()).isEqualTo(500);
            assertThat(result.errorCategory()).isEqualTo(ErrorCategory.TARGET_DOWN);
        }
    }

    @Test
    void anUnreachableTargetIsDownWithItsCategory() throws IOException {
        // given
        int port = HttpCheckFixture.unusedPort();
        HttpCheckExecutor executor = HttpCheckFixture.executor(address -> true);

        // when
        CheckResult result = executor.execute(HttpCheckFixture.check(port));

        // then
        assertThat(result.state()).isEqualTo(CheckState.DOWN);
        assertThat(result.errorCategory()).isEqualTo(ErrorCategory.TARGET_DOWN);
        assertThat(result.httpStatus()).isNull();
    }

    @Test
    void aBlockedAddressIsNeverConnected() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            HttpCheckExecutor executor = HttpCheckFixture.executor(address -> false);
            int port = server.port();

            // when
            CheckResult result = executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(result.state()).isEqualTo(CheckState.UNKNOWN);
            assertThat(result.errorCategory()).isEqualTo(ErrorCategory.LOCATION_NETWORK);
            assertThat(server.requests()).isZero();
        }
    }

    @Test
    void blockedEgressNeverMakesTheTargetDown() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            HttpCheckExecutor executor = HttpCheckFixture.executor(address -> false);

            // when
            int port = server.port();
            CheckResult result = executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(result.state()).isEqualTo(CheckState.UNKNOWN);
            assertThat(result.errorCategory()).isEqualTo(ErrorCategory.LOCATION_NETWORK);
        }
    }

    @Test
    void aMixedDnsAnswerIsBlockedAsAWhole() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            EgressPolicy policy = EgressTestPolicies.allowingPrivateNetworks();
            HttpCheckEnvironment environment = HttpCheckFixture.environment(
                    policy::allowsAll,
                    HttpCheckFixture.sslContext(),
                    (host, timeout) ->
                            List.of(InetAddress.ofLiteral("10.0.0.1"), InetAddress.ofLiteral("169.254.169.254")));

            // when
            int port = server.port();
            HttpCheckExecutor executor = HttpCheckFixture.executor(environment);
            CheckResult result = executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(result.state()).isEqualTo(CheckState.UNKNOWN);
            assertThat(result.errorCategory()).isEqualTo(ErrorCategory.LOCATION_NETWORK);
            assertThat(server.requests()).isZero();
        }
    }
}
