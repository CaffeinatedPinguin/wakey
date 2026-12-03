package dev.wakey.security.auditlog;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditOutcome;
import dev.wakey.audit.AuditSource;
import dev.wakey.web.actor.CurrentUser;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authentication.event.LogoutSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

/** INFO on successful login and logout, WARN on a failed login; never logs tokens or secrets. */
@Slf4j
@Component
@RequiredArgsConstructor
final class AuthenticationLog {

    private static final String SESSION_OBJECT_TYPE = "session";

    private static final String ANONYMOUS_OBJECT_ID = "anonymous";

    private static final String[] USER_NAME_CLAIMS = {
        StandardClaimNames.PREFERRED_USERNAME, StandardClaimNames.EMAIL, StandardClaimNames.NAME
    };

    private final AuditLog auditLog;

    @EventListener
    void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        Authentication authentication = event.getAuthentication();
        CurrentUser user = CurrentUser.from(authentication);
        String username = userName(authentication);
        log.info("login succeeded for subject {} (username: {}, admin: {})", user.subject(), username, user.admin());
        recordSession(SecurityAuditAction.LOGIN, user, username);
    }

    @EventListener
    void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
        Authentication authentication = event.getAuthentication();
        String reason = reason(event.getException());
        String address = address(authentication);
        String username = userName(authentication);
        log.warn("login failed: reason={} address={} username={}", reason, address, username);
        recordFailure(failureDetails(reason, address, username));
    }

    @EventListener
    void onLogoutSuccess(LogoutSuccessEvent event) {
        Authentication authentication = event.getAuthentication();
        CurrentUser user = CurrentUser.from(authentication);
        String username = userName(authentication);
        log.info("logout succeeded for subject {} (username: {})", user.subject(), username);
        recordSession(SecurityAuditAction.LOGOUT, user, username);
    }

    private void recordSession(SecurityAuditAction action, CurrentUser user, @Nullable String username) {
        Map<String, Object> details = loginDetails(username, user.issuer());
        AuditActor actor = AuditActor.of(user.subject(), false);
        String objectId = user.subject();
        AuditChange change = new AuditChange(action.getCode(), SESSION_OBJECT_TYPE, objectId, null, actor, details);
        auditLog.recordSecurityEvent(change, AuditOutcome.SUCCESS, AuditSource.UI);
    }

    private void recordFailure(Map<String, Object> details) {
        AuditChange change = new AuditChange(
                SecurityAuditAction.LOGIN.getCode(),
                SESSION_OBJECT_TYPE,
                ANONYMOUS_OBJECT_ID,
                null,
                AuditActor.SYSTEM,
                details);
        auditLog.recordSecurityEvent(change, AuditOutcome.DENIED, AuditSource.UI);
    }

    private static Map<String, Object> loginDetails(@Nullable String username, String issuer) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("username", username);
        details.put("issuer", issuer);
        return details;
    }

    private static Map<String, Object> failureDetails(
            String reason, @Nullable String address, @Nullable String username) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reason", reason);
        details.put("address", address);
        details.put("username", username);
        return details;
    }

    private static String reason(RuntimeException exception) {
        if (exception instanceof OAuth2AuthenticationException oauth2) {
            return oauth2.getError().getErrorCode();
        }
        return exception.getClass().getSimpleName();
    }

    private static @Nullable String address(Authentication authentication) {
        if (authentication.getDetails() instanceof WebAuthenticationDetails details) {
            return details.getRemoteAddress();
        }
        return null;
    }

    private static @Nullable String userName(Authentication authentication) {
        if (authentication.getPrincipal() instanceof OidcUser oidcUser) {
            return claimUserName(oidcUser);
        }
        return null;
    }

    private static @Nullable String claimUserName(OidcUser oidcUser) {
        for (String claim : USER_NAME_CLAIMS) {
            Object value = oidcUser.getClaim(claim);
            if (value instanceof String name && !name.isBlank()) {
                return name;
            }
        }
        return null;
    }
}
