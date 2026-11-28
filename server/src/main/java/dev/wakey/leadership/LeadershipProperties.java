package dev.wakey.leadership;

import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The instance identity, the lease TTL and the loop tick from {@code wakey.leadership.*}. */
@Validated
@ConfigurationProperties(prefix = "wakey.leadership")
public record LeadershipProperties(
        @NotBlank String holderId,
        @DurationMin(millis = 1000) Duration ttl,
        @DurationMin(millis = 1) Duration tick) {}
