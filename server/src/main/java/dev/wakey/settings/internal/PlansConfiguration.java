package dev.wakey.settings.internal;

import dev.wakey.settings.definition.InstanceDefaultsProperties;
import dev.wakey.settings.plan.PlansProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Binds the plan definitions and validates them once, when the application starts. The validation
 * auto-configuration is imported explicitly so a slice test with only this configuration still runs
 * Bean Validation on the bound plans.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({InstanceDefaultsProperties.class, PlansProperties.class})
@Import(ValidationAutoConfiguration.class)
class PlansConfiguration {

    @Bean
    PlanCatalog planCatalog(PlansProperties plans) {
        return PlanCatalog.from(plans.plans());
    }
}
