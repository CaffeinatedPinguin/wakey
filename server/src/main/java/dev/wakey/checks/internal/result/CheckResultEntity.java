package dev.wakey.checks.internal.result;

import dev.wakey.checks.CheckState;
import dev.wakey.checks.execution.CheckResult;
import dev.wakey.checks.execution.ErrorCategory;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** One stored measurement of a check. */
@Table("check_result")
public record CheckResultEntity(
        @Id UUID id,
        UUID checkId,
        String locationId,
        Instant checkedAt,
        CheckState state,
        @Nullable ErrorCategory errorCategory,
        @Nullable Integer httpStatus,
        @Nullable Integer durationMs,
        @Nullable String protocolVersion,
        @Nullable String phases) {

    static CheckResultEntity from(UUID checkId, CheckResult result) {
        @Nullable String providedLocation = result.locationId();
        String locationId = providedLocation == null ? CheckResult.SERVER_LOCATION : providedLocation;
        Instant checkedAt = result.checkedAt();
        UUID id = resultId(checkId, locationId, checkedAt);
        return new CheckResultEntity(
                id,
                checkId,
                locationId,
                checkedAt,
                result.state(),
                result.errorCategory(),
                result.httpStatus(),
                result.durationMs(),
                result.protocolVersion(),
                result.phases());
    }

    /** The same message always gets the same id, so the primary key rejects a redelivery. */
    private static UUID resultId(UUID checkId, String locationId, Instant checkedAt) {
        String key = checkId + "|" + locationId + "|" + checkedAt;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    CheckResult toResult() {
        return new CheckResult(
                locationId, checkedAt, state, errorCategory, httpStatus, durationMs, protocolVersion, phases);
    }
}
