package dev.wakey;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;
import org.junit.jupiter.api.Tag;

/**
 * Server rules from the review of the spaces pull request (ADR 0005, "Reguły z review warstwy
 * przestrzeni"): placement of controllers, operations without headers, errors as codes, ports, data
 * access, Spring beans, configuration properties and API DTOs.
 */
@AnalyzeClasses(packages = "dev.wakey", importOptions = ImportOption.DoNotIncludeTests.class)
@Tag("guard")
class ServerConventionsTest {

    /** The ports ADR 0005 allows with a single production implementation. */
    private static final Set<String> PORTS = Set.of(
            "dev.wakey.leadership.LeaderLease",
            "dev.wakey.messaging.MessageQueue",
            "dev.wakey.checks.execution.CheckExecutor",
            "dev.wakey.ratelimit.RateLimiter");

    /** The modules that may use JdbcClient: hand-written SQL with locks and measurement results (ADR 0005). */
    private static final String[] JDBC_CLIENT_PACKAGES = {
        "dev.wakey.leadership..", "dev.wakey.messaging..", "dev.wakey.results.."
    };

    private static final String REST_CONTROLLER = "org.springframework.web.bind.annotation.RestController";

    private static final String REQUEST_HEADER = "org.springframework.web.bind.annotation.RequestHeader";

    private static final String HTTP_HEADERS = "org.springframework.http.HttpHeaders";

    private static final String COMPONENT = "org.springframework.stereotype.Component";

    private static final String LOMBOK_GENERATED = "lombok.Generated";

    private static final Set<String> INJECTION_QUALIFIERS = Set.of(
            "org.springframework.beans.factory.annotation.Qualifier",
            "org.springframework.beans.factory.annotation.Value");

    private static final String SPRING_DATA_REPOSITORY = "org.springframework.data.repository.Repository";

    private static final String PAGE_QUERY = "dev.wakey.web.paging.PageQuery";

    private static final String VALID = "jakarta.validation.Valid";

    private static final String DEFAULT_VALUE = "org.springframework.boot.context.properties.bind.DefaultValue";

    private static final DescribedPredicate<JavaClass> READS_REQUEST_HEADERS = DescribedPredicate.describe(
            "are a request header or the headers holder",
            type -> type.getName().equals(HTTP_HEADERS) || type.getName().equals(REQUEST_HEADER));

    private static final ArchCondition<JavaMethod> VALIDATE_PAGE_QUERY_PARAMETERS =
            new ArchCondition<>("mark a PageQuery parameter with @Valid") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    for (JavaParameter parameter : method.getParameters()) {
                        String type = parameter.getRawType().getName();
                        boolean pageQuery = PAGE_QUERY.equals(type);
                        boolean validated = parameter.isAnnotatedWith(VALID);
                        if (pageQuery && !validated) {
                            String message = method.getFullName() + " takes a PageQuery without @Valid.";
                            events.add(SimpleConditionEvent.violated(parameter, message));
                        }
                    }
                }
            };

    private static final ArchCondition<JavaClass> BE_A_PORT_OR_HAVE_TWO_IMPLEMENTATIONS =
            new ArchCondition<>("be a port from ADR 0005 or have at least two implementations") {
                @Override
                public void check(JavaClass javaClass, ConditionEvents events) {
                    boolean port = PORTS.contains(javaClass.getName());
                    boolean repository = javaClass.isAssignableTo(SPRING_DATA_REPOSITORY);
                    int implementations = javaClass.getSubclasses().size();
                    if (!port && !repository && implementations < 2) {
                        String message = javaClass.getName() + " is an interface with " + implementations
                                + " implementation(s); use the class directly or add it to the ports in ADR 0005.";
                        events.add(SimpleConditionEvent.violated(javaClass, message));
                    }
                }
            };

    private static final ArchCondition<JavaClass> GET_DEPENDENCIES_FROM_A_LOMBOK_CONSTRUCTOR =
            new ArchCondition<>("get dependencies from a @RequiredArgsConstructor") {
                @Override
                public void check(JavaClass javaClass, ConditionEvents events) {
                    for (JavaConstructor constructor : javaClass.getConstructors()) {
                        boolean handWritten = !constructor.getParameters().isEmpty()
                                && !constructor.isAnnotatedWith(LOMBOK_GENERATED)
                                && !hasQualifiedParameter(constructor);
                        if (handWritten) {
                            String message = constructor.getFullName()
                                    + " is hand-written; use @RequiredArgsConstructor (or a @Qualifier/@Value parameter).";
                            events.add(SimpleConditionEvent.violated(javaClass, message));
                        }
                    }
                }
            };

    @ArchTest
    static final ArchRule controllersLiveInAWebSubpackage = classes()
            .that()
            .areAnnotatedWith(REST_CONTROLLER)
            .should()
            .resideInAPackage("dev.wakey.*.web")
            .because("a module keeps its HTTP adapter in a private web subpackage (ADR 0005)");

    @ArchTest
    static final ArchRule operationsDoNotReadHeaders =
            noClasses().that().areAnnotatedWith(REST_CONTROLLER).should().dependOnClassesThat(READS_REQUEST_HEADERS);

    @ArchTest
    static final ArchRule exceptionsLiveInWeb = classes()
            .that()
            .resideInAPackage("dev.wakey..")
            .and()
            .areAssignableTo(Throwable.class)
            .should()
            .resideInAPackage("dev.wakey.web..")
            .because("a module throws ApiException with its ErrorCode enum instead of its own exception classes")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule errorCodesAreEnums = classes()
            .that()
            .implement("dev.wakey.web.error.ErrorCode")
            .should()
            .beEnums()
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule interfacesArePorts = classes()
            .that()
            .resideInAPackage("dev.wakey..")
            .and()
            .areInterfaces()
            .and()
            .areNotAnnotations()
            .and()
            .doNotHaveSimpleName("package-info")
            .should(BE_A_PORT_OR_HAVE_TWO_IMPLEMENTATIONS)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jdbcClientOnlyInSqlModules = noClasses()
            .that()
            .resideOutsideOfPackages(JDBC_CLIENT_PACKAGES)
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.jdbc.core.simple.JdbcClient")
            .because("aggregates are Spring Data JDBC repositories (ADR 0005)");

    @ArchTest
    static final ArchRule beansUseLombokConstructors = classes()
            .that()
            .resideInAPackage("dev.wakey..")
            .and()
            .areMetaAnnotatedWith(COMPONENT)
            .should(GET_DEPENDENCIES_FROM_A_LOMBOK_CONSTRUCTOR);

    @ArchTest
    static final ArchRule configurationPropertiesAreNotHttp = noClasses()
            .that()
            .areAnnotatedWith("org.springframework.boot.context.properties.ConfigurationProperties")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.http..", "org.springframework.web..", "dev.wakey.web..")
            .because("configuration holds values; validation errors of a request belong to the web layer");

    @ArchTest
    static final ArchRule apiSchemasOnlyOnWebDtos = noClasses()
            .that()
            .resideOutsideOfPackages("dev.wakey.web..", "dev.wakey.*.web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("io.swagger.v3.oas.annotations..")
            .because("API DTOs are separate records in the web layer (ADR 0006)");

    @ArchTest
    static final ArchRule pageQueryParametersAreValidated = methods()
            .that()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(REST_CONTROLLER)
            .should(VALIDATE_PAGE_QUERY_PARAMETERS)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule noDefaultValueInPropertyClasses = noClasses()
            .that()
            .resideInAPackage("dev.wakey..")
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(DEFAULT_VALUE)
            .because("defaults live only in application.yml");

    private static boolean hasQualifiedParameter(JavaConstructor constructor) {
        for (JavaParameter parameter : constructor.getParameters()) {
            for (String qualifier : INJECTION_QUALIFIERS) {
                if (parameter.isAnnotatedWith(qualifier)) {
                    return true;
                }
            }
        }
        return false;
    }
}
