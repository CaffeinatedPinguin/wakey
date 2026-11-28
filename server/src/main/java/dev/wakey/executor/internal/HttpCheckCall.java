package dev.wakey.executor.internal;

import dev.wakey.executor.internal.HttpCheckFailure.FailureCause;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslHandler;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import org.jspecify.annotations.Nullable;
import reactor.netty.http.HttpProtocol;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.client.HttpClientResponse;

/**
 * One HTTP exchange on a fresh connection to the pinned address, with phase observations. HTTPS
 * targets negotiate HTTP/2 or HTTP/1.1 over ALPN and use the injected TLS context, which keeps the
 * URI host for SNI and certificate checks. The pinned resolver group is closed after the exchange.
 */
final class HttpCheckCall {

    private static final int HTTPS_PORT = 443;

    private static final int HTTP_PORT = 80;

    private final SslContext sslContext;

    HttpCheckCall(SslContext sslContext) {
        this.sslContext = sslContext;
    }

    Outcome execute(URI target, InetAddress address, Duration timeout, HttpCheckPhases phases) {
        boolean secure = isSecure(target);
        InetSocketAddress pinned = new InetSocketAddress(address, portOf(target, secure));
        HttpPinnedAddressResolverGroup resolvers = new HttpPinnedAddressResolverGroup(pinned);
        try {
            HttpClient client = HttpClient.newConnection()
                    .resolver(resolvers)
                    .doOnChannelInit((observer, channel, remoteAddress) ->
                            channel.pipeline().addFirst(new HttpConnectPhaseHandler(phases)))
                    .doOnResponse((response, connection) -> phases.firstByte());
            HttpClient prepared = secure ? secure(client, phases) : client;
            var future = prepared.get().uri(target).response().timeout(timeout).toFuture();
            Outcome outcome;
            try {
                @Nullable HttpClientResponse response = future.get();
                outcome = completed(response);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                future.cancel(true);
                throw new IllegalStateException("HTTP check interrupted", exception);
            } catch (ExecutionException exception) {
                Throwable cause = Objects.requireNonNullElse(exception.getCause(), exception);
                boolean connected = phases.isConnected();
                FailureCause reason = HttpCheckFailure.classifyNetwork(cause, connected);
                outcome = Outcome.failed(reason);
            }
            return outcome;
        } finally {
            resolvers.close();
        }
    }

    private static Outcome completed(@Nullable HttpClientResponse response) {
        Outcome outcome;
        if (response == null) {
            outcome = Outcome.failed(FailureCause.LOCAL_NETWORK_ERROR);
        } else {
            int status = response.status().code();
            outcome = Outcome.answered(status, protocolVersion(response));
        }
        return outcome;
    }

    private HttpClient secure(HttpClient client, HttpCheckPhases phases) {
        return client.protocol(HttpProtocol.H2, HttpProtocol.HTTP11)
                .secure(spec -> spec.sslContext(sslContext).handlerConfigurator(handler -> markTls(handler, phases)));
    }

    private static String protocolVersion(HttpClientResponse response) {
        String text = response.version().text();
        return text.startsWith("HTTP/2") ? "HTTP/2" : text;
    }

    private static void markTls(SslHandler handler, HttpCheckPhases phases) {
        handler.handshakeFuture().addListener(future -> {
            if (future.isSuccess()) {
                phases.tlsFinished();
            }
        });
    }

    private static boolean isSecure(URI target) {
        return "https".equalsIgnoreCase(target.getScheme());
    }

    private static int portOf(URI target, boolean secure) {
        int port = target.getPort();
        if (port >= 0) {
            return port;
        }
        return secure ? HTTPS_PORT : HTTP_PORT;
    }

    /** The one outcome of an exchange: an answer, or the classified reason it did not arrive. */
    record Outcome(
            int status,
            @Nullable String protocolVersion,
            @Nullable FailureCause failure) {

        static Outcome answered(int status, String protocolVersion) {
            return new Outcome(status, protocolVersion, null);
        }

        static Outcome failed(FailureCause cause) {
            return new Outcome(0, null, cause);
        }
    }
}
