package dev.wakey.spaces;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The closed set of audit action codes of the spaces module. */
@Getter
@RequiredArgsConstructor
public enum SpaceAuditAction {
    SPACE_PUT("space.put"),
    MEMBER_ADD("space_member.add"),
    MEMBER_ROLE("space_member.role"),
    MEMBER_REMOVE("space_member.remove");

    private final String code;
}
