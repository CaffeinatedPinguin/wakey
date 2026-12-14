package dev.wakey.web.error;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.validation.Constraint;
import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Keeps the field error code derived from a constraint name anchored in the one ErrorCode catalog. */
@Tag("guard")
class ConstraintErrorCodesTest {

    @Test
    void everyCustomConstraintHasAnErrorCode() {
        // given
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("dev.wakey");
        List<JavaClass> constraints = classes.stream()
                .filter(javaClass -> javaClass.isAnnotatedWith(Constraint.class.getName()))
                .toList();
        Set<String> codes = errorCodes(classes);

        // when one custom constraint is the control-character building block of another one
        List<String> missingCodes = constraints.stream()
                .filter(constraint -> !isBuildingBlock(constraint, constraints))
                .map(ConstraintErrorCodesTest::wireCode)
                .filter(code -> !codes.contains(code))
                .toList();

        // then
        assertThat(constraints).isNotEmpty();
        assertThat(missingCodes).isEmpty();
    }

    private static Set<String> errorCodes(JavaClasses classes) {
        return classes.stream()
                .filter(javaClass -> javaClass.isAssignableTo(ErrorCode.class))
                .filter(JavaClass::isEnum)
                .map(JavaClass::reflect)
                .flatMap(ConstraintErrorCodesTest::enumCodes)
                .map(ErrorCode::getCode)
                .collect(Collectors.toSet());
    }

    private static Stream<ErrorCode> enumCodes(Class<?> type) {
        Object[] constants = Objects.requireNonNull(type.getEnumConstants());
        return Arrays.stream(constants).map(ErrorCode.class::cast);
    }

    private static boolean isBuildingBlock(JavaClass constraint, List<JavaClass> constraints) {
        return constraints.stream()
                .filter(other -> !other.equals(constraint))
                .anyMatch(other -> other.isAnnotatedWith(constraint.getName()));
    }

    private static String wireCode(JavaClass constraint) {
        Class<?> type = constraint.reflect();
        return ApiFieldErrors.codeOf(type.asSubclass(Annotation.class));
    }
}
