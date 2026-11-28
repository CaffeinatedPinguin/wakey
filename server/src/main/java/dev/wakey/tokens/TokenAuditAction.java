package dev.wakey.tokens;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The closed set of audit action codes of the tokens module. */
@Getter
@RequiredArgsConstructor
public enum TokenAuditAction {
    CREATE("token.create"),
    REVOKE("token.revoke"),
    REVOKE_ALL("token.revoke_all");

    private final String code;
}
