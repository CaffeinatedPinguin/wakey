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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Maps the check deletion and documents its error answer together. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Operation(summary = "Delete a check together with its results and tags")
@ApiResponses({
    @ApiResponse(responseCode = "403", description = "The role does not allow changing checks in this space.")
})
@RequestMapping(path = CheckPaths.ITEM, method = RequestMethod.DELETE)
public @interface DeleteCheckOperation {}
