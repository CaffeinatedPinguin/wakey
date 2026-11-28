package dev.wakey.web;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Instance-wide API limits; the page size is capped so a client cannot ask for an unbounded list. */
@Validated
@ConfigurationProperties(prefix = "wakey.api")
public record ApiProperties(
        @Positive int defaultPageSize, @Positive int maxPageSize) {

    @AssertTrue(message = "wakey.api.default-page-size must not exceed wakey.api.max-page-size")
    public boolean isDefaultPageSizeWithinTheMaximum() {
        return defaultPageSize <= maxPageSize;
    }

    public int pageSize(@Nullable Integer limit) {
        if (limit == null) {
            return defaultPageSize;
        }
        return Math.max(1, Math.min(limit, maxPageSize));
    }
}
