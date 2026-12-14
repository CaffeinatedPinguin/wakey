package dev.wakey.testsupport;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

/**
 * Keeps the integration suite on the shared Spring context. Only the classes below may customise
 * the context, because they need a value or a bean that the whole run cannot share; any other test
 * with its own property source, import or dynamic property source must move its data to the shared
 * test profile.
 *
 * <p>This guard deliberately imports the test classes (no {@code DoNotIncludeTests}), because it
 * inspects the integration tests themselves.
 */
@AnalyzeClasses(packages = "dev.wakey")
@Tag("guard")
class IntegrationContextGuardTest {

    private static final Set<String> ALLOWED_CONTEXT_CLASSES = Set.of(
            "dev.wakey.checks.internal.CheckQueryCountTest",
            "dev.wakey.security.SessionMaxAgeIntegrationTest",
            "dev.wakey.security.OidcProviderIntegrationTest",
            "dev.wakey.spaces.SpaceListQueryCountTest",
            "dev.wakey.spaces.SpaceRoleTransactionTest",
            "dev.wakey.tokens.MemberRemovalRollbackIntegrationTest",
            "dev.wakey.tokens.internal.TokenQueryCountTest",
            "dev.wakey.spaces.web.DefaultPageSizeIntegrationTest",
            "dev.wakey.web.openapi.OpenApiDisabledTest");

    private static final DescribedPredicate<JavaClass> GUARDED_CLASS = DescribedPredicate.describe(
            "is a concrete integration test or a class allowed to customise the context",
            IntegrationContextGuardTest::isGuarded);

    @ArchTest
    static final ArchRule integrationTestsShareOneSpringContextExceptForTheGlobalOnes =
            classes().that(GUARDED_CLASS).should(customiseTheContextOnlyWhenAllowed());

    private static ArchCondition<JavaClass> customiseTheContextOnlyWhenAllowed() {
        return new ArchCondition<>("customise the Spring context only when allowed") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                boolean allowed = ALLOWED_CONTEXT_CLASSES.contains(javaClass.getName());
                boolean integrationTest = isIntegrationTest(javaClass);
                boolean ownContext = hasOwnContext(javaClass);
                if (allowed && (!integrationTest || !ownContext)) {
                    String message = javaClass.getName() + " is allowed to customise the context but is not a concrete"
                            + " integration test with its own context; update ALLOWED_CONTEXT_CLASSES.";
                    events.add(SimpleConditionEvent.violated(javaClass, message));
                } else if (integrationTest && ownContext && !allowed) {
                    String message = javaClass.getName() + " customises the Spring context; move its data to the shared"
                            + " test profile or add it to ALLOWED_CONTEXT_CLASSES.";
                    events.add(SimpleConditionEvent.violated(javaClass, message));
                }
            }
        };
    }

    private static boolean isGuarded(JavaClass javaClass) {
        return isIntegrationTest(javaClass) || ALLOWED_CONTEXT_CLASSES.contains(javaClass.getName());
    }

    private static boolean isIntegrationTest(JavaClass javaClass) {
        return javaClass.isAssignableTo(PostgresIntegrationTest.class)
                && !javaClass.getModifiers().contains(JavaModifier.ABSTRACT);
    }

    private static boolean hasOwnContext(JavaClass javaClass) {
        return javaClass.isAnnotatedWith(TestPropertySource.class.getName())
                || javaClass.isAnnotatedWith(Import.class.getName())
                || javaClass.isAnnotatedWith(ActiveProfiles.class.getName())
                || javaClass.getMethods().stream()
                        .anyMatch(method -> method.isAnnotatedWith(DynamicPropertySource.class.getName()));
    }
}
