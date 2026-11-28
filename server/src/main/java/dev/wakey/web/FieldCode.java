package dev.wakey.web;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * The wire codes of input-shape constraints that never reach the public error-code catalogue: they
 * describe one field of a request body instead of a top-level failure.
 */
@Getter
@RequiredArgsConstructor
enum FieldCode implements ErrorCode {
    HTTP_URL(HttpStatus.BAD_REQUEST, "The URL must be an absolute http or https URL with a host.");

    private final HttpStatus status;

    private final String detail;
}
