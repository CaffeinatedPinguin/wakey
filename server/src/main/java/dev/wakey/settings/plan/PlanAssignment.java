package dev.wakey.settings.plan;

import dev.wakey.audit.AuditActor;
import dev.wakey.settings.SettingAudit;
import dev.wakey.settings.internal.PlanCatalog;
import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.SpaceView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Assigns a plan to a resolved space. The Admin rule belongs to the HTTP resolver; this use case
 * resolves the requested plan and records the change.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlanAssignment {

    private final SpaceService spaces;

    private final PlanCatalog plans;

    private final SettingAudit audit;

    /**
     * Assigns a configured plan idempotently and records the change when the plan differs. The plan
     * is validated before the space is written, so an unknown plan changes nothing and leaves no
     * assignment log.
     */
    @Transactional
    public void assign(SpaceView space, String planName, AuditActor auditActor) {
        String oldPlan = plans.nameOrDefault(space.planName());
        plans.plan(planName);
        spaces.assignPlan(space, planName);
        if (!oldPlan.equals(planName)) {
            audit.planChanged(space, oldPlan, planName, auditActor);
            log.info(
                    "Assigned plan {} to space {} (was {}) by {} {}",
                    planName,
                    space.slug(),
                    oldPlan,
                    auditActor.kind(),
                    auditActor.subject());
        }
    }
}
