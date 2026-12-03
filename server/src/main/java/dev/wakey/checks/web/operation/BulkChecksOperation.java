package dev.wakey.checks.web.operation;

import dev.wakey.checks.web.CheckPaths;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Maps the bulk operation and documents its answers together. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Operation(summary = "Pause, resume or delete many checks at once")
@ApiResponses({
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true),
    @ApiResponse(responseCode = "400", description = "The request is invalid."),
    @ApiResponse(responseCode = "403", description = "The role does not allow changing checks in this space."),
    @ApiResponse(
            responseCode = "409",
            description = "The number of matching checks changed since the dialog was shown.")
})
@RequestMapping(path = CheckPaths.BULK, method = RequestMethod.POST, produces = MediaType.APPLICATION_JSON_VALUE)
public @interface BulkChecksOperation {}
