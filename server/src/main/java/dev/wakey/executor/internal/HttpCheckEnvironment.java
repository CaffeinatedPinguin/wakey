package dev.wakey.executor.internal;

import io.netty.handler.ssl.SslContext;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The collaborators an HTTP check needs besides the clock: the egress policy for a whole DNS
 * answer, the one-time name lookup, the TLS context used for HTTPS targets and the resolver groups
 * that pin one approved address.
 */
record HttpCheckEnvironment(
        Predicate<List<InetAddress>> addressPolicy,
        BiFunction<String, Duration, List<InetAddress>> lookup,
        SslContext sslContext,
        Function<InetSocketAddress, HttpPinnedAddressResolverGroup> resolverGroups) {

    HttpCheckEnvironment(
            Predicate<List<InetAddress>> addressPolicy,
            BiFunction<String, Duration, List<InetAddress>> lookup,
            SslContext sslContext) {
        this(addressPolicy, lookup, sslContext, HttpPinnedAddressResolverGroup::new);
    }
}
