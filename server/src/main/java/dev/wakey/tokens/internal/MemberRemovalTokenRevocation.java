package dev.wakey.tokens.internal;

import dev.wakey.spaces.member.SpaceMemberRemoved;
import dev.wakey.tokens.ApiTokens;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Revokes the removed member's tokens in that space inside the membership-removal transaction; a
 * failure here rolls the removal back.
 */
@Component
@RequiredArgsConstructor
class MemberRemovalTokenRevocation {

    private final ApiTokens tokens;

    @EventListener
    void revokeOnMemberRemoved(SpaceMemberRemoved event) {
        tokens.revokeAllOfRemovedMember(event.spaceId(), event.issuer(), event.subject());
    }
}
