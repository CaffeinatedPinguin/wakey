package dev.wakey.settings;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditTarget;
import dev.wakey.spaces.SpaceView;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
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

    void settingSet(UUID spaceId, SettingValue value, @Nullable String oldValue, AuditActor actor) {
        Map<String, Object> details = changeDetails(oldValue, value.value());
        AuditTarget target =
                new AuditTarget(SettingAuditAction.SET.getCode(), SETTING_OBJECT_TYPE, value.key(), spaceId);
        auditLog.record(AuditChange.success(target, actor, details));
    }

    void settingReset(UUID spaceId, String key, @Nullable String oldValue, AuditActor actor) {
        Map<String, Object> details = changeDetails(oldValue, null);
        AuditTarget target = new AuditTarget(SettingAuditAction.RESET.getCode(), SETTING_OBJECT_TYPE, key, spaceId);
        auditLog.record(AuditChange.success(target, actor, details));
    }

    public void planChanged(SpaceView space, String oldPlan, String newPlan, AuditActor actor) {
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
