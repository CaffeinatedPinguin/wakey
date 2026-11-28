package dev.wakey.settings;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditTarget;
import dev.wakey.spaces.SpaceView;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Appends the settings audit events; details hold the old and the new value only. */
@Component
@RequiredArgsConstructor
public class SettingAudit {

    private static final String SETTING_OBJECT_TYPE = "space_setting";

    private static final String SPACE_OBJECT_TYPE = "space";

    private final AuditLog auditLog;

    void settingChanged(SettingChange change) {
        Map<String, Object> details = changeDetails(change.oldValue(), change.newValue());
        AuditActor actor = change.actor();
        AuditTarget target = new AuditTarget(change.action(), SETTING_OBJECT_TYPE, change.key(), change.spaceId());
        auditLog.record(AuditChange.success(target, actor, details));
    }

    void planChanged(SpaceView space, String oldPlan, String newPlan, AuditActor actor) {
        Map<String, Object> details = changeDetails(oldPlan, newPlan);
        AuditTarget target =
                new AuditTarget(SettingAuditAction.PLAN.getCode(), SPACE_OBJECT_TYPE, space.slug(), space.id());
        auditLog.record(AuditChange.success(target, actor, details));
    }

    private static Map<String, Object> changeDetails(@Nullable String oldValue, @Nullable String newValue) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("old", oldValue);
        details.put("new", newValue);
        return details;
    }
}
