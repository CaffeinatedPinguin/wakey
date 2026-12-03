package dev.wakey.spaces.member;

import dev.wakey.spaces.validation.InvalidIssuer;
import dev.wakey.spaces.validation.InvalidSubject;

/** The OIDC issuer and subject pair that identifies a member, without the role. */
public record SpaceMemberId(
        @InvalidIssuer String issuer, @InvalidSubject String subject) {}
