package dev.wakey.settings;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The closed set of audit action codes of the settings module. */
@Getter
@RequiredArgsConstructor
public enum SettingAuditAction {
    SET("setting.set"),
    RESET("setting.reset"),
    PLAN("space.plan");

    private final String code;
}
