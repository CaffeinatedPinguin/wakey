package dev.wakey.security;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The closed set of audit action codes of the security module. */
@Getter
@RequiredArgsConstructor
public enum SecurityAuditAction {
    LOGIN("login"),
    LOGOUT("logout"),
    ACCESS_DENIED("access.denied");

    private final String code;
}
