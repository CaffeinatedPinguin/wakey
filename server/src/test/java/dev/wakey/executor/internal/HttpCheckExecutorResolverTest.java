package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class HttpCheckExecutorResolverTest {

    @Test
    void theResolverGroupIsClosedAfterACheck() throws IOException {
        // given
        List<HttpPinnedAddressResolverGroup> groups = new CopyOnWriteArrayList<>();
        Function<InetSocketAddress, HttpPinnedAddressResolverGroup> factory = pinned -> {
            HttpPinnedAddressResolverGroup group = new HttpPinnedAddressResolverGroup(pinned);
            groups.add(group);
            return group;
        };
        HttpCheckEnvironment environment = new HttpCheckEnvironment(
                addresses -> true,
                (host, timeout) -> List.of(HttpCheckFixture.LOOPBACK),
                HttpCheckFixture.sslContext(),
                factory);
        try (HttpTestServer server = new HttpTestServer(200)) {
            // when
            int port = server.port();
            HttpCheckFixture.executor(environment).execute(HttpCheckFixture.check(port));

            // then
            assertThat(groups).hasSize(1);
            boolean closed = groups.get(0).isClosed();
            assertThat(closed).isTrue();
        }
    }
}
