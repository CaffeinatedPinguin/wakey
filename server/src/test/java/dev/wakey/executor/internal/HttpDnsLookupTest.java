package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.wakey.executor.internal.HttpCheckOutcome.FailureCause;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class HttpDnsLookupTest {

    private static final String[] EGRESS_PROPERTIES = {
        "wakey.egress.blocked-ranges=192.0.2.0/24", "wakey.egress.private-ranges=10.0.0.0/8"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(HttpCheckConfiguration.class)
            .withBean(Clock.class, Clock::systemUTC)
            .withBean(ObjectMapper.class, JsonMapper.builder()::build);

    @Test
    void aDnsTimeoutIsALocationError() {
        // given
        try (HttpDnsLookup lookup = new HttpDnsLookup(Duration.ofSeconds(1))) {
            // when / then
            assertThatThrownBy(() -> lookup.resolve("wakey-dns-timeout.test", Duration.ZERO))
                    .isInstanceOf(IllegalStateException.class)
                    .satisfies(error -> {
                        Throwable cause = error.getCause();
                        assertThat(HttpCheckFailure.lookupCause(cause)).isEqualTo(FailureCause.DNS_FAILURE);
                    });
        }
    }

    @Test
    void anInvalidQueryTimeoutMarginStopsTheStartup() {
        // when / then
        runner.withPropertyValues(EGRESS_PROPERTIES)
                .withPropertyValues("wakey.checks.dns.query-timeout-margin=0ms")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void theHttpLookupUsesTheConfiguredQueryTimeoutMargin() {
        // when / then
        runner.withPropertyValues(EGRESS_PROPERTIES)
                .withPropertyValues("wakey.checks.dns.query-timeout-margin=250ms")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    HttpDnsLookup.DnsLookupProperties properties =
                            context.getBean(HttpDnsLookup.DnsLookupProperties.class);
                    assertThat(properties.queryTimeoutMargin()).isEqualTo(Duration.ofMillis(250));
                    assertThat(context).hasSingleBean(HttpDnsLookup.class);
                });
    }
}
