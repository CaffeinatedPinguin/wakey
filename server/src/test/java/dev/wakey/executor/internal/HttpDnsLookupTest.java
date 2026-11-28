package dev.wakey.executor.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.wakey.executor.internal.HttpCheckOutcome.FailureCause;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class HttpDnsLookupTest {

    @Test
    void aDnsTimeoutIsALocationError() {
        // given
        try (HttpDnsLookup lookup = new HttpDnsLookup()) {
            // when / then
            assertThatThrownBy(() -> lookup.resolve("wakey-dns-timeout.test", Duration.ZERO))
                    .isInstanceOf(IllegalStateException.class)
                    .satisfies(error -> {
                        Throwable cause = error.getCause();
                        assertThat(HttpCheckFailure.lookupCause(cause)).isEqualTo(FailureCause.DNS_FAILURE);
                    });
        }
    }
}
