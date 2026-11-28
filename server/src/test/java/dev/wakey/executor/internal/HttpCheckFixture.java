package dev.wakey.executor.internal;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.CheckType;
import io.netty.handler.ssl.SslContext;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import javax.net.ssl.SSLException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Builds HTTP checks and executors that resolve the test host to loopback. */
final class HttpCheckFixture {

    static final String HOST = "checks.test";

    static final InetAddress LOOPBACK = InetAddress.ofLiteral("127.0.0.1");

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private static final SslContext DEFAULT_SSL_CONTEXT = defaultSslContext();

    private HttpCheckFixture() {}

    static HttpCheckExecutor executor(Predicate<List<InetAddress>> policy) {
        return executor(policy, DEFAULT_SSL_CONTEXT);
    }

    static HttpCheckExecutor executor(Predicate<List<InetAddress>> policy, SslContext sslContext) {
        HttpCheckEnvironment environment =
                new HttpCheckEnvironment(policy, (host, timeout) -> List.of(LOOPBACK), sslContext);
        return executor(environment);
    }

    static HttpCheckExecutor executor(HttpCheckEnvironment environment) {
        HttpCheckOutcome outcome = new HttpCheckOutcome(MAPPER);
        return new HttpCheckExecutor(environment, Clock.systemUTC(), outcome);
    }

    static HttpCheckEnvironment environment(
            Predicate<List<InetAddress>> policy,
            SslContext sslContext,
            BiFunction<String, Duration, List<InetAddress>> lookup) {
        return new HttpCheckEnvironment(policy, lookup, sslContext);
    }

    static Check check(int port) {
        return check(target(port));
    }

    static Check check(int port, int timeoutSeconds) {
        return check(target(port), timeoutSeconds);
    }

    static Check check(String target) {
        return check(target, 5);
    }

    static Check check(String target, int timeoutSeconds) {
        return new Check(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "test",
                CheckType.HTTP,
                target,
                60,
                timeoutSeconds,
                0,
                null,
                null,
                null,
                false,
                null,
                List.of(),
                CheckState.UNKNOWN,
                0L,
                Instant.EPOCH,
                Instant.EPOCH);
    }

    static Check httpsCheck(String host, int port) {
        return check("https://" + host + ":" + port + "/");
    }

    static String target(int port) {
        return "http://" + HOST + ":" + port + "/";
    }

    static int unusedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 1, LOOPBACK)) {
            return socket.getLocalPort();
        }
    }

    static ObjectMapper mapper() {
        return MAPPER;
    }

    static SslContext sslContext() {
        return DEFAULT_SSL_CONTEXT;
    }

    private static SslContext defaultSslContext() {
        try {
            return HttpCheckConfiguration.clientSslContext();
        } catch (SSLException exception) {
            throw new IllegalStateException("Cannot build the default test SSL context", exception);
        }
    }
}
