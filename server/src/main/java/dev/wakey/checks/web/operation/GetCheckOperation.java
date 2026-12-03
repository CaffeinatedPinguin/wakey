package dev.wakey.checks.web.operation;

import dev.wakey.checks.web.CheckPaths;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Maps the single check read and documents its answer together. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Operation(summary = "Read one check of a space with its newest result")
@ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
@RequestMapping(path = CheckPaths.ITEM, method = RequestMethod.GET, produces = MediaType.APPLICATION_JSON_VALUE)
public @interface GetCheckOperation {}
