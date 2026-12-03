package dev.wakey.checks.web.model;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.CheckType;
import dev.wakey.checks.PausedReason;
import dev.wakey.checks.execution.CheckResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A check as seen by the caller, optionally with its newest result. */
@Schema(description = "A check as seen by the caller")
public record CheckResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, implementation = CheckType.class, enumAsRef = true)
        CheckType type,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String target,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int intervalSeconds,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int timeoutSeconds,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int retries,

        @Schema(description = "The optional group name") @Nullable
        String groupName,

        @Schema(description = "The optional description") @Nullable
        String description,

        @Schema(description = "The optional runbook address") @Nullable
        String runbookUrl,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean paused,

        @Schema(
                description = "Why monitoring is paused, if it is",
                implementation = PausedReason.class,
                enumAsRef = true)
        @Nullable
        PausedReason pausedReason,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, implementation = CheckState.class, enumAsRef = true)
        CheckState state,

        @Schema(
                description = "Whether the check has no successful result yet and needs a configuration review",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean needsConfigurationReview,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt,

        @Schema(description = "The newest result, present only when the caller reads one check") @Nullable
        CheckResultResponse lastResult) {

    public static CheckResponse from(Check check, @Nullable CheckResult lastResult, boolean needsConfigurationReview) {
        @Nullable CheckResultResponse result = lastResult == null ? null : CheckResultResponse.from(lastResult);
        return new CheckResponse(
                check.id(),
                check.name(),
                check.type(),
                check.target(),
                check.intervalSeconds(),
                check.timeoutSeconds(),
                check.retries(),
                check.groupName(),
                check.description(),
                check.runbookUrl(),
                check.paused(),
                check.pausedReason(),
                check.tags(),
                check.state(),
                needsConfigurationReview,
                check.version(),
                check.createdAt(),
                check.updatedAt(),
                result);
    }
}
