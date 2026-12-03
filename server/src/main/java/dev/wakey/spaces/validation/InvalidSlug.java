package dev.wakey.spaces.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Pattern;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declarative check of the one slug rule, composed from the built-in pattern rule. It reports one
 * violation, so the wire code stays {@code invalid_slug}; a null value is left to the null checks.
 */
@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Pattern(regexp = SpaceSlug.PATTERN)
@ReportAsSingleViolation
public @interface InvalidSlug {

    String message() default "invalid space slug";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
