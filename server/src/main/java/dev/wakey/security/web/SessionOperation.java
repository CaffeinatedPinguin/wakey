package dev.wakey.security.web;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

/**
 * Marks an operation as session-only: it documents the session security scheme and the 403 answer a
 * bearer token receives before any rule runs. The response codes specific to the operation stay on
 * the method.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SecurityRequirement(name = SessionOperation.SESSION_AUTH)
@ApiResponse(
        responseCode = "403",
        description = "The caller uses an API token.",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ProblemDetail.class)))
@interface SessionOperation {

    /** The OpenAPI security scheme of the browser session; the same name the token module defines. */
    String SESSION_AUTH = "sessionAuth";
}
