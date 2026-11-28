package dev.wakey.executor.internal;

import dev.wakey.executor.internal.HttpCheckOutcome.FailureCause;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslHandler;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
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

    private final SslContext sslContext;

    private final Function<InetSocketAddress, HttpPinnedAddressResolverGroup> resolverGroups;

    HttpCheckCall(SslContext sslContext, Function<InetSocketAddress, HttpPinnedAddressResolverGroup> resolverGroups) {
        this.sslContext = sslContext;
        this.resolverGroups = resolverGroups;
    }

    Outcome execute(URI target, InetSocketAddress pinned, Duration timeout, HttpCheckPhases phases) {
        HttpPinnedAddressResolverGroup resolvers = resolverGroups.apply(pinned);
        try {
            HttpClient client = HttpClient.newConnection()
                    .resolver(resolvers)
                    .doOnChannelInit((observer, channel, remoteAddress) ->
                            channel.pipeline().addFirst(new HttpConnectPhaseHandler(phases)))
                    .doOnResponse((response, connection) -> phases.firstByte());
            HttpClient prepared = isSecure(target) ? secure(client, phases) : client;
            var future = prepared.get().uri(target).response().timeout(timeout).toFuture();
            @Nullable HttpClientResponse response = null;
            @Nullable Outcome outcome = null;
            try {
                response = future.get();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                future.cancel(true);
                throw new IllegalStateException("HTTP check interrupted", exception);
            } catch (ExecutionException exception) {
                Throwable cause = Objects.requireNonNullElse(exception.getCause(), exception);
                boolean connected = phases.isConnected();
                FailureCause reason = HttpCheckFailure.classifyNetwork(cause, connected);
                outcome = new Failure(reason);
            }
            if (outcome == null) {
                outcome = completed(response);
            }
            return outcome;
        } finally {
            resolvers.close();
        }
    }

    private static Outcome completed(@Nullable HttpClientResponse response) {
        Outcome outcome;
        if (response == null) {
            outcome = new Failure(FailureCause.LOCAL_NETWORK_ERROR);
        } else {
            int status = response.status().code();
            String protocolVersion = protocolVersion(response);
            outcome = new Success(new Result(status, protocolVersion));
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

    /** The outcome of one exchange: either a response or the classified reason it did not arrive. */
    sealed interface Outcome permits Success, Failure {}

    /** A completed HTTP exchange. */
    record Success(Result result) implements Outcome {}

    /** A failed exchange with its classification. */
    record Failure(FailureCause cause) implements Outcome {}

    /** The status and negotiated protocol of one completed exchange. */
    record Result(int status, String protocolVersion) {}
}
