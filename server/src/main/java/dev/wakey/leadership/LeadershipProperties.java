package dev.wakey.leadership;

import jakarta.validation.constraints.AssertTrue;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The instance identity and lease TTL from {@code wakey.leadership.*}. */
@Validated
@ConfigurationProperties(prefix = "wakey.leadership")
public record LeadershipProperties(String holderId, Duration ttl) {

    @AssertTrue(message = "wakey.leadership.ttl must be positive")
    public boolean isTtlPositive() {
        return ttl.isPositive();
    }
}
