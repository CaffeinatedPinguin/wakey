package dev.wakey.settings.web;

import dev.wakey.spaces.access.AdminOnly;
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

/** Maps the plan assignment and documents its answers together. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AdminOnly
@Operation(operationId = "putSpacePlan", summary = "Assign a plan to a space idempotently")
@ApiResponses({
    @ApiResponse(responseCode = "204", description = "The plan was assigned."),
    @ApiResponse(responseCode = "400", description = "The requested plan is not configured on this instance."),
    @ApiResponse(responseCode = "403", description = "Only an administrator can assign a plan.")
})
@RequestMapping(
        path = SettingsHttp.PLAN,
        method = RequestMethod.PUT,
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE)
@interface PutSpacePlanOperation {}
