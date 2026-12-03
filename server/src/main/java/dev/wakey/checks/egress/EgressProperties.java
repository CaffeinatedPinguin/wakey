package dev.wakey.checks.egress;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The instance egress policy from {@code wakey.egress.*}. The ranges live only in
 * {@code application.yml}; this record binds them and the LAN switch. The fixed floor in
 * {@link EgressPolicy} stays in code and cannot be switched off.
 */
@Validated
@ConfigurationProperties(prefix = "wakey.egress")
public record EgressProperties(
        boolean allowPrivateNetworks,
        @NotEmpty List<String> blockedRanges,
        @NotEmpty List<String> privateRanges) {}
