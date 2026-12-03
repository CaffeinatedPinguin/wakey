package dev.wakey.spaces.validation;

import dev.wakey.web.DisplayText;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

/** Validates that a single-line value carries no control, separator or surrogate code point. */
public final class NoControlCharactersValidator implements ConstraintValidator<NoControlCharacters, String> {

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        return value == null || !DisplayText.hasForbiddenCodePoint(value);
    }
}
