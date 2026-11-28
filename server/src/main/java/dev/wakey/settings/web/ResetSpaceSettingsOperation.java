package dev.wakey.settings.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Maps the settings reset and documents its answers together. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Operation(operationId = "resetSpaceSettings", summary = "Reset every space setting to the plan values")
@ApiResponses({
    @ApiResponse(responseCode = "204", description = "The overrides were removed."),
    @ApiResponse(responseCode = "403", description = "The caller cannot change the settings of this space.")
})
@RequestMapping(path = SettingsHttp.COLLECTION, method = RequestMethod.DELETE)
@interface ResetSpaceSettingsOperation {}
