package dev.wakey.spaces.web.operation;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Maps the member role change and documents its answers together. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Tag(name = "spaces")
@Operation(summary = "Change a member's role")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "The request contains invalid fields."),
    @ApiResponse(responseCode = "403", description = "Access is denied.")
})
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequestMapping(path = "/role", method = RequestMethod.PUT, produces = MediaType.APPLICATION_JSON_VALUE)
public @interface ChangeSpaceMemberRoleOperation {}
