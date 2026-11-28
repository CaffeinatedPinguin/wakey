package dev.wakey.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ApiPropertiesTest {

    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void aDefaultPageSizeAboveTheMaximumFailsValidation() {
        // when
        Set<ConstraintViolation<ApiProperties>> violations = VALIDATOR.validate(new ApiProperties(101, 100));

        // then
        assertThat(violations).isNotEmpty();
        assertThat(violations)
                .anyMatch(
                        violation -> violation.getPropertyPath().toString().equals("defaultPageSizeWithinTheMaximum"));
    }

    @Test
    void nonPositivePageSizesFailValidation() {
        // when
        Set<ConstraintViolation<ApiProperties>> violations = VALIDATOR.validate(new ApiProperties(0, 0));

        // then
        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("defaultPageSize", "maxPageSize");
    }

    @Test
    void pageSizeIsAlwaysBetweenOneAndTheMaximum() {
        // given
        ApiProperties properties = new ApiProperties(20, 100);

        // when
        int belowMinimum = properties.pageSize(0);
        int negative = properties.pageSize(-5);
        int aboveMaximum = properties.pageSize(101);
        int missing = properties.pageSize(null);
        int inRange = properties.pageSize(50);

        // then
        assertThat(belowMinimum).isEqualTo(1);
        assertThat(negative).isEqualTo(1);
        assertThat(aboveMaximum).isEqualTo(100);
        assertThat(missing).isEqualTo(20);
        assertThat(inRange).isEqualTo(50);
    }
}
