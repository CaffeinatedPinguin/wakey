package dev.wakey.executor.internal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.CheckType;
import dev.wakey.checks.egress.EgressPolicy;
import io.netty.handler.ssl.SslContext;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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

    static HttpCheckExecutor executor(boolean allowAll) {
        return executor(allowAll, DEFAULT_SSL_CONTEXT);
    }

    static HttpCheckExecutor executor(boolean allowAll, SslContext sslContext) {
        return executor(policy(allowAll), sslContext, List.of(LOOPBACK));
    }

    static HttpCheckExecutor executor(boolean allowAll, SslContext sslContext, List<InetAddress> addresses) {
        return executor(policy(allowAll), sslContext, addresses);
    }

    static HttpCheckExecutor executor(EgressPolicy policy) {
        return executor(policy, DEFAULT_SSL_CONTEXT, List.of(LOOPBACK));
    }

    static HttpCheckExecutor executor(EgressPolicy policy, SslContext sslContext, List<InetAddress> addresses) {
        HttpDnsLookup dnsLookup = mock(HttpDnsLookup.class);
        doReturn(addresses).when(dnsLookup).resolve(anyString(), any(Duration.class));
        return executor(policy, dnsLookup, sslContext);
    }

    static HttpCheckExecutor executor(EgressPolicy policy, HttpDnsLookup dnsLookup, SslContext sslContext) {
        return executor(policy, dnsLookup, new HttpCheckCall(sslContext));
    }

    static HttpCheckExecutor executor(EgressPolicy policy, HttpDnsLookup dnsLookup, HttpCheckCall call) {
        return new HttpCheckExecutor(policy, dnsLookup, call, Clock.systemUTC(), MAPPER);
    }

    static EgressPolicy policy(boolean allowAll) {
        EgressPolicy policy = mock(EgressPolicy.class);
        doReturn(allowAll).when(policy).allowsAll(anyList());
        return policy;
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
