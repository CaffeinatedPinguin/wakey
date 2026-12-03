package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.checks.CheckState;
import dev.wakey.checks.execution.CheckResult;
import java.io.IOException;
import java.net.InetAddress;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class HttpCheckExecutorConnectionTest {

    @Test
    void theConnectionUsesTheResolvedIpAndKeepsTheHostHeader() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            HttpCheckExecutor executor = HttpCheckFixture.executor(true);
            int port = server.port();
            String expectedHost = HttpCheckFixture.HOST + ":" + port;

            // when
            executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(server.hostHeader()).isEqualTo(expectedHost);
            assertThat(server.remoteAddress()).isEqualTo(HttpCheckFixture.LOOPBACK);
        }
    }

    @Test
    void everyCheckOpensANewConnection() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            HttpCheckExecutor executor = HttpCheckFixture.executor(true);
            int port = server.port();

            // when
            executor.execute(HttpCheckFixture.check(port));
            executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(server.remotePorts()).hasSize(2);
        }
    }

    @Test
    void phasesAndProtocolVersionAreRecorded() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            HttpCheckExecutor executor = HttpCheckFixture.executor(true);
            int port = server.port();

            // when
            CheckResult result = executor.execute(HttpCheckFixture.check(port));
            String phasesJson = Objects.requireNonNull(result.phases());
            var phases = HttpCheckFixture.mapper().readTree(phasesJson);
            boolean dnsRecorded = phases.path("dnsMs").isNumber();
            boolean connectRecorded = phases.path("connectMs").isNumber();
            boolean firstByteRecorded = phases.path("firstByteMs").isNumber();
            boolean totalRecorded = phases.path("totalMs").isNumber();

            // then
            assertThat(result.protocolVersion()).isEqualTo("HTTP/1.1");
            assertThat(dnsRecorded).isTrue();
            assertThat(connectRecorded).isTrue();
            assertThat(firstByteRecorded).isTrue();
            assertThat(totalRecorded).isTrue();
        }
    }

    @Test
    void theNextAddressIsTriedWhenTheFirstDoesNotConnect() throws IOException {
        // given
        try (HttpTestServer server = new HttpTestServer(200)) {
            InetAddress refused = InetAddress.ofLiteral("127.0.0.2");
            List<InetAddress> addresses = List.of(refused, HttpCheckFixture.LOOPBACK);
            HttpCheckExecutor executor = HttpCheckFixture.executor(true, HttpCheckFixture.sslContext(), addresses);

            // when
            int port = server.port();
            CheckResult result = executor.execute(HttpCheckFixture.check(port));

            // then
            assertThat(result.state()).isEqualTo(CheckState.UP);
            assertThat(server.requests()).isEqualTo(1);
        }
    }
}
