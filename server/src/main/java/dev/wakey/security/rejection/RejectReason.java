package dev.wakey.security.rejection;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The closed set of fixed reasons a rejected request is logged with. */
@Getter
@RequiredArgsConstructor
public enum RejectReason {
    ACCESS_DENIED("access-denied"),
    CSRF_TOKEN_MISSING("csrf-token-missing"),
    CSRF_TOKEN_INVALID("csrf-token-invalid"),
    MISSING_AUTHENTICATION("missing-authentication"),
    INVALID_TOKEN("invalid-token"),
    INSUFFICIENT_SCOPE("insufficient-scope"),
    RATE_LIMITED_PLAN("plan-limit"),
    RATE_LIMITED_LOGIN("too-many-attempts");

    private final String wireName;
}
