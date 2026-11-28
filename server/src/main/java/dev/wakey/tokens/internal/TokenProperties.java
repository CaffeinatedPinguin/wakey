package dev.wakey.tokens.internal;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Instance limits for API tokens; the owner limit keeps one member from filling a space. */
@Validated
@ConfigurationProperties(prefix = "wakey.tokens")
public record TokenProperties(@Positive int maxPerOwner) {}
