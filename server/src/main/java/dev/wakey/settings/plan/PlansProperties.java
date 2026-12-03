package dev.wakey.settings.plan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The plan definitions from {@code wakey.plans.*}. Bean Validation runs after binding, so an invalid
 * plan stops the startup with the property name and the reason instead of a hand-written check. No
 * plan at all means the built-in unrestricted {@code default} plan.
 */
@Validated
@ConfigurationProperties(prefix = "wakey")
public record PlansProperties(Map<String, @Valid PlanProperties> plans) {

    public PlansProperties {
        plans = plans == null ? Map.of() : Map.copyOf(plans);
    }

    @AssertTrue(message = "Exactly one plan must set wakey.plans.<name>.default=true")
    public boolean hasExactlyOneDefaultPlan() {
        return plans.isEmpty() || defaultPlanCount() == 1L;
    }

    private long defaultPlanCount() {
        return plans.values().stream().filter(PlanProperties::defaultPlan).count();
    }
}
