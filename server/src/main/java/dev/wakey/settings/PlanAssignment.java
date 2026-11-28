package dev.wakey.settings;

import dev.wakey.audit.AuditActor;
import dev.wakey.settings.internal.PlanCatalog;
import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.SpaceView;
import dev.wakey.web.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Assigns a plan to a space. The admin rule belongs to the space writer; this use case resolves the
 * requested plan and records the change.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlanAssignment {

    private final SpaceService spaces;

    private final PlanCatalog plans;

    private final SettingAudit audit;

    /**
     * Assigns a configured plan idempotently and records the change when the plan differs. The
     * writer checks the admin rule before the requested name is resolved, so a non-admin cannot
     * probe plan names; the plan is validated before the space is written, so an unknown plan
     * changes nothing and leaves no assignment log.
     */
    @Transactional
    public void assign(CurrentUser actor, String slug, String planName, AuditActor auditActor) {
        SpaceView view = spaces.view(actor, slug);
        String oldPlan = plans.nameOrDefault(view.planName());
        spaces.requireAdmin(actor);
        plans.plan(planName);
        spaces.assignPlan(actor, slug, planName);
        if (!oldPlan.equals(planName)) {
            audit.planChanged(view, oldPlan, planName, auditActor);
            log.info(
                    "Assigned plan {} to space {} (was {}) by {} {}",
                    planName,
                    slug,
                    oldPlan,
                    auditActor.kind(),
                    actor.subject());
        }
    }
}
