package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.checks.CheckState;
import dev.wakey.checks.execution.ErrorCategory;
import dev.wakey.executor.internal.HttpCheckFailure.FailureCause;
import io.netty.channel.ConnectTimeoutException;
import io.netty.handler.timeout.ReadTimeoutException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.security.cert.CertificateException;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import javax.net.ssl.SSLException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class HttpCheckFailureTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("networkFailures")
    void everyNetworkFailureMapsToItsStateAndCategory(
            String description,
            Throwable error,
            boolean connected,
            FailureCause expected,
            CheckState state,
            ErrorCategory category) {
        // when
        FailureCause actual = HttpCheckFailure.classifyNetwork(error, connected);

        // then
        assertThat(actual).as(description).isEqualTo(expected);
        assertThat(actual.state()).as(description).isEqualTo(state);
        assertThat(actual.category()).as(description).isEqualTo(category);
    }

    private static Stream<Arguments> networkFailures() {
        return Stream.of(
                Arguments.of(
                        "connect timeout",
                        new ConnectTimeoutException("connect timed out"),
                        false,
                        FailureCause.TARGET_TIMEOUT,
                        CheckState.DOWN,
                        ErrorCategory.TARGET_DOWN),
                Arguments.of(
                        "timeout before the connection",
                        new TimeoutException(),
                        false,
                        FailureCause.TARGET_TIMEOUT,
                        CheckState.DOWN,
                        ErrorCategory.TARGET_DOWN),
                Arguments.of(
                        "read timeout after the connection",
                        ReadTimeoutException.INSTANCE,
                        true,
                        FailureCause.TARGET_TIMEOUT,
                        CheckState.DOWN,
                        ErrorCategory.TARGET_DOWN),
                Arguments.of(
                        "tls handshake failure",
                        new SSLException("handshake failed"),
                        false,
                        FailureCause.TARGET_TLS_ERROR,
                        CheckState.DOWN,
                        ErrorCategory.TARGET_DOWN),
                Arguments.of(
                        "unknown certificate authority",
                        new CertificateException("unknown authority"),
                        false,
                        FailureCause.TARGET_TLS_ERROR,
                        CheckState.DOWN,
                        ErrorCategory.TARGET_DOWN),
                Arguments.of(
                        "no route to host",
                        new NoRouteToHostException("no route"),
                        false,
                        FailureCause.LOCAL_NETWORK_ERROR,
                        CheckState.UNKNOWN,
                        ErrorCategory.LOCATION_NETWORK),
                Arguments.of(
                        "connection refused",
                        new ConnectException("connection refused"),
                        false,
                        FailureCause.TARGET_REFUSED,
                        CheckState.DOWN,
                        ErrorCategory.TARGET_DOWN),
                Arguments.of(
                        "wrapped connection refused",
                        new RuntimeException(new ConnectException("connection refused")),
                        false,
                        FailureCause.TARGET_REFUSED,
                        CheckState.DOWN,
                        ErrorCategory.TARGET_DOWN),
                Arguments.of(
                        "unknown failure before the connection",
                        new IOException("connection reset"),
                        false,
                        FailureCause.LOCAL_NETWORK_ERROR,
                        CheckState.UNKNOWN,
                        ErrorCategory.LOCATION_NETWORK));
    }
}
