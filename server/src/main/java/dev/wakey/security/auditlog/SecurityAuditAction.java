package dev.wakey.security.auditlog;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The closed set of audit action codes of the security module. */
@Getter
@RequiredArgsConstructor
public enum SecurityAuditAction {
    LOGIN("login"),
    LOGOUT("logout"),
    SESSION_REVOKED("session.revoked"),
    OTHER_SESSIONS_REVOKED("session.revoked.others"),
    ACCESS_DENIED("access.denied");

    private final String code;
}
