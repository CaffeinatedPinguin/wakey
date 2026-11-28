package dev.wakey;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.modules.syntax.AllowedModuleDependencies.allow;
import static com.tngtech.archunit.library.modules.syntax.ModuleDependencyScope.consideringOnlyDependenciesBetweenModules;
import static com.tngtech.archunit.library.modules.syntax.ModuleRuleDefinition.modules;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.AccessTarget;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.GeneralCodingRules;
import com.tngtech.archunit.library.modules.syntax.AllowedModuleDependencies;
import dev.wakey.web.CurrentUser;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

@AnalyzeClasses(packages = "dev.wakey", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT_PACKAGE = "dev.wakey";

    private static final String SHARED_ROLE = "shared";

    private static final String REST_CONTROLLER = "org.springframework.web.bind.annotation.RestController";

    /** A module is the first package segment; its name is the value captured by {@code (*)}. */
    private static final String MODULE_PACKAGE_PATTERN = ROOT_PACKAGE + ".(*)..";

    /** Every module lists the modules it may depend on; a new module or edge is a deliberate change. */
    private static final Map<String, Set<String>> MODULE_DEPENDENCIES = Map.ofEntries(
            dependencyEntry("audit"),
            dependencyEntry("checks", "audit", "settings", "spaces", "web"),
            dependencyEntry("config"),
            dependencyEntry("leadership"),
            dependencyEntry("messaging"),
            dependencyEntry("settings", "audit", "spaces", "web"),
            dependencyEntry("spaces", "audit", "web"),
            dependencyEntry("tokens", "audit", "spaces", "web"),
            dependencyEntry("web"),
            dependencyEntry("security", "audit", "web", "tokens", "spaces"),
            dependencyEntry("executor", "leadership", "messaging"),
            dependencyEntry("alerts", "leadership", "messaging"));

    /** Every module belongs to a role; modules of one role may depend only on that role and shared modules. */
    private static final Map<String, String> MODULE_ROLES = Map.ofEntries(
            Map.entry("audit", SHARED_ROLE),
            Map.entry("checks", SHARED_ROLE),
            Map.entry("config", SHARED_ROLE),
            Map.entry("leadership", SHARED_ROLE),
            Map.entry("messaging", SHARED_ROLE),
            Map.entry("settings", SHARED_ROLE),
            Map.entry("spaces", SHARED_ROLE),
            Map.entry("tokens", SHARED_ROLE),
            Map.entry("web", SHARED_ROLE),
            Map.entry("security", SHARED_ROLE),
            Map.entry("executor", "executor"),
            Map.entry("alerts", "alerts"));

    /** A module is visible to the others only through its main package; the spaces web contract is public. */
    private static final DescribedPredicate<JavaClass> PUBLIC_MODULE_CLASSES =
            resideInAPackage("dev.wakey.*").or(resideInAPackage("dev.wakey.spaces.web"));

    private static final String[] DECLARED_MODULE_PACKAGES = MODULE_DEPENDENCIES.keySet().stream()
            .map(module -> ROOT_PACKAGE + "." + module + "..")
            .toArray(String[]::new);

    private static final AllowedModuleDependencies ALLOWED_MODULE_DEPENDENCIES = allowedModuleDependencies();

    private static final Set<String> WALL_CLOCK_TYPES = Set.of(
            "java.time.Instant",
            "java.time.LocalDate",
            "java.time.LocalDateTime",
            "java.time.LocalTime",
            "java.time.OffsetDateTime",
            "java.time.ZonedDateTime",
            "java.time.Year",
            "java.time.YearMonth");

    private static final DescribedPredicate<JavaMethodCall> CALLS_WALL_CLOCK =
            new DescribedPredicate<>("call a wall-clock method") {
                @Override
                public boolean test(JavaMethodCall call) {
                    AccessTarget.MethodCallTarget target = call.getTarget();
                    String owner = target.getOwner().getName();
                    boolean noArgumentNow = target.getName().equals("now")
                            && target.getRawParameterTypes().isEmpty()
                            && WALL_CLOCK_TYPES.contains(owner);
                    boolean fixedClock = owner.equals("java.time.Clock")
                            && (target.getName().equals("systemUTC")
                                    || target.getName().equals("systemDefaultZone"));
                    return noArgumentNow || fixedClock;
                }
            };

    @ArchTest
    static final ArchRule doesNotAccessStandardStreams = GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule doesNotThrowGenericExceptions = GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @ArchTest
    static final ArchRule doesNotUseJavaUtilLogging = GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

    @ArchTest
    static final ArchRule doesNotUseFieldInjection = GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule doesNotUseDeprecatedApi = GeneralCodingRules.DEPRECATED_API_SHOULD_NOT_BE_USED;

    @ArchTest
    static final ArchRule doesNotUseJavaNetHttp = noClasses()
            .that()
            .resideInAPackage("dev.wakey..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("java.net.http..");

    @ArchTest
    static final ArchRule doesNotReadTheWallClockOutsideTheClockConfiguration = noClasses()
            .that()
            .resideInAPackage("dev.wakey..")
            .and()
            .doNotHaveSimpleName("ClockConfiguration")
            .should()
            .callMethodWhere(CALLS_WALL_CLOCK);

    @ArchTest
    static final ArchRule domainDoesNotDependOnSpring = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("org.springframework..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule modulesFollowTheirAllowedDependencies = modules()
            .definedByPackages(MODULE_PACKAGE_PATTERN)
            .should()
            .respectTheirAllowedDependencies(ALLOWED_MODULE_DEPENDENCIES, consideringOnlyDependenciesBetweenModules())
            .andShould()
            .onlyDependOnEachOtherThroughClassesThat(PUBLIC_MODULE_CLASSES)
            .andShould()
            .beFreeOfCycles();

    @ArchTest
    static final ArchRule everyModuleIsDeclaredInTheDependencyMap = classes()
            .that()
            .resideInAPackage(ROOT_PACKAGE + "..")
            .and()
            .resideOutsideOfPackage(ROOT_PACKAGE)
            .should()
            .resideInAnyPackage(DECLARED_MODULE_PACKAGES)
            .because("a new module is a deliberate change to MODULE_DEPENDENCIES");

    @ArchTest
    static final ArchRule noControllerMethodTakesAnAuthenticationParameter = noClasses()
            .that()
            .areAnnotatedWith(REST_CONTROLLER)
            .should()
            .dependOnClassesThat()
            .areAssignableTo(Authentication.class);

    @ArchTest
    static final ArchRule noControllerCallsTheCurrentUserFactory = noClasses()
            .that()
            .areAnnotatedWith(REST_CONTROLLER)
            .should()
            .callMethod(CurrentUser.class, "from", Authentication.class);

    @Test
    void moduleDependenciesStayWithinTheirRole() {
        // when
        Set<String> modules = MODULE_DEPENDENCIES.keySet();

        // then
        assertThat(MODULE_ROLES.keySet()).containsExactlyInAnyOrderElementsOf(modules);
        for (Map.Entry<String, Set<String>> module : MODULE_DEPENDENCIES.entrySet()) {
            String role = MODULE_ROLES.get(module.getKey());
            for (String dependency : module.getValue()) {
                assertThat(MODULE_ROLES.get(dependency))
                        .as("%s in role %s must not depend on %s", module.getKey(), role, dependency)
                        .isIn(role, SHARED_ROLE);
            }
        }
    }

    private static Map.Entry<String, Set<String>> dependencyEntry(String module, String... dependencies) {
        return Map.entry(module, Set.of(dependencies));
    }

    private static AllowedModuleDependencies allowedModuleDependencies() {
        List<Map.Entry<String, Set<String>>> modules = List.copyOf(MODULE_DEPENDENCIES.entrySet());
        Map.Entry<String, Set<String>> first = modules.getFirst();
        AllowedModuleDependencies dependencies =
                allow().fromModule(first.getKey()).toModules(targetsOf(first));
        for (Map.Entry<String, Set<String>> module : modules.subList(1, modules.size())) {
            dependencies = dependencies.fromModule(module.getKey()).toModules(targetsOf(module));
        }
        return dependencies;
    }

    private static String[] targetsOf(Map.Entry<String, Set<String>> module) {
        return module.getValue().toArray(String[]::new);
    }
}
