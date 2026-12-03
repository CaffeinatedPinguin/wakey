package dev.wakey.spaces.validation;

import dev.wakey.spaces.member.SpaceMember;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Checks a member subject against the one identity rule: not blank, at most {@link #max()} characters
 * and no control, format, line or paragraph separator characters. It is composed from the built-in
 * rules and reports one violation, so the wire code stays {@code invalid_subject}.
 */
@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@NotBlank
@Size(max = SpaceMember.SUBJECT_MAX_LENGTH)
@NoControlCharacters
@ReportAsSingleViolation
public @interface InvalidSubject {

    String message() default "invalid member identity";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    int max() default SpaceMember.SUBJECT_MAX_LENGTH;
}
