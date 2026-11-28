package dev.wakey.ratelimit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The instance limits: the remembered keys and the login-attempt bucket of one client address. */
@Validated
@ConfigurationProperties(prefix = "wakey.rate-limit")
public record RateLimitProperties(
        @Positive int maxKeys, @Valid @NotNull RateLimit login) {}
