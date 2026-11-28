package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.resolver.AddressResolver;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;

class HttpPinnedAddressResolverGroupTest {

    @Test
    void thePinnedAddressIsTheOnlyResolution() {
        // given
        InetSocketAddress pinned = new InetSocketAddress(HttpCheckFixture.LOOPBACK, 8080);
        InetSocketAddress unresolved = InetSocketAddress.createUnresolved(HttpCheckFixture.HOST, 8080);
        EventLoopGroup eventLoops = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        HttpPinnedAddressResolverGroup group = new HttpPinnedAddressResolverGroup(pinned);
        try {
            AddressResolver<InetSocketAddress> resolver = group.getResolver(eventLoops.next());

            // when
            var resolved = resolver.resolve(unresolved).syncUninterruptibly().getNow();

            // then
            assertThat(resolved).isEqualTo(pinned);
        } finally {
            group.close();
            eventLoops.shutdownGracefully().syncUninterruptibly();
        }
    }
}
