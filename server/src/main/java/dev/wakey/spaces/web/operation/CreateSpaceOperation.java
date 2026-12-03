package dev.wakey.spaces.web.operation;

import dev.wakey.spaces.web.CreatedWithLocation;
import dev.wakey.spaces.web.SpacesHttp;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Maps the create operation and documents its answers together. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Tag(name = "spaces")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "The request is invalid."),
    @ApiResponse(responseCode = "403", description = "Access is denied."),
    @ApiResponse(responseCode = "409", description = "A space with that slug already exists.")
})
@RequestMapping(path = SpacesHttp.PATH, method = RequestMethod.POST, produces = MediaType.APPLICATION_JSON_VALUE)
@CreatedWithLocation
public @interface CreateSpaceOperation {}
