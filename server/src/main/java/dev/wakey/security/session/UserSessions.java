package dev.wakey.security.session;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditOutcome;
import dev.wakey.audit.AuditSource;
import dev.wakey.security.SecurityProperties;
import dev.wakey.security.auditlog.SecurityAuditAction;
import dev.wakey.tokens.TokenSecrets;
import dev.wakey.web.actor.CurrentUser;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/**
 * Lists and ends the browser sessions of one member. The Spring Session JDBC principal index stores
 * the subject only, so it finds the candidates and the stored authentication decides the issuer. The
 * session id stays internal: callers get a truncated digest identifier instead.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserSessions {

    private static final int OPAQUE_ID_LENGTH = 22;

    private static final String SESSION_OBJECT_TYPE = "session";

    private static final Comparator<SessionView> NEWEST_FIRST =
            Comparator.comparing(SessionView::lastUsedAt).reversed().thenComparing(SessionView::id);

    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    private final SecurityProperties properties;

    private final AuditLog auditLog;

    public void invalidateAll(String issuer, String subject) {
        log.debug("Invalidating sessions of issuer {} and subject {}", issuer, subject);
        int ended = deleteWhere(issuer, subject, session -> true);
        log.info("Ended {} sessions of issuer {} and subject {}", ended, issuer, subject);
    }

    public List<SessionView> list(CurrentUser user, @Nullable String currentSessionId) {
        Duration sessionMaxAge = properties.sessionMaxAge();
        List<SessionView> views = new ArrayList<>();
        for (Session session : sessionsOf(user.issuer(), user.subject())) {
            views.add(SessionView.of(session, currentSessionId, sessionMaxAge));
        }
        views.sort(NEWEST_FIRST);
        log.debug("Listed {} sessions of subject {}", views.size(), user.subject());
        return List.copyOf(views);
    }

    public void revoke(CurrentUser user, String opaqueId) {
        int ended = deleteWhere(
                user.issuer(),
                user.subject(),
                session -> SessionView.idOf(session).equals(opaqueId));
        if (ended == 0) {
            throw new ApiException(CommonError.NOT_FOUND);
        }
        log.info("Ended 1 session of issuer {} and subject {}", user.issuer(), user.subject());
        recordSessionsEnded(SecurityAuditAction.SESSION_REVOKED, user, ended);
    }

    public void revokeOthers(CurrentUser user, @Nullable String currentSessionId) {
        int ended = deleteWhere(
                user.issuer(), user.subject(), session -> !Objects.equals(session.getId(), currentSessionId));
        log.info("Ended {} other sessions of issuer {} and subject {}", ended, user.issuer(), user.subject());
        recordSessionsEnded(SecurityAuditAction.OTHER_SESSIONS_REVOKED, user, ended);
    }

    private void recordSessionsEnded(SecurityAuditAction action, CurrentUser user, int ended) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("issuer", user.issuer());
        details.put("ended", ended);
        AuditActor actor = AuditActor.of(user.subject(), false);
        AuditChange change =
                new AuditChange(action.getCode(), SESSION_OBJECT_TYPE, user.subject(), null, actor, details);
        auditLog.recordSecurityEvent(change, AuditOutcome.SUCCESS, AuditSource.UI);
    }

    private int deleteWhere(String issuer, String subject, Predicate<Session> predicate) {
        int ended = 0;
        for (Session session : sessionsOf(issuer, subject)) {
            if (predicate.test(session)) {
                sessions.deleteById(session.getId());
                ended++;
            }
        }
        return ended;
    }

    private List<Session> sessionsOf(String issuer, String subject) {
        Map<String, ? extends Session> candidates = sessions.findByPrincipalName(subject);
        List<Session> matching = new ArrayList<>();
        for (Session session : candidates.values()) {
            if (belongsTo(session, issuer, subject)) {
                matching.add(session);
            }
        }
        return matching;
    }

    private static boolean belongsTo(Session session, String issuer, String subject) {
        Object attribute = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        if (attribute instanceof SecurityContext context) {
            Authentication authentication = context.getAuthentication();
            return authentication != null && isSameUser(authentication, issuer, subject);
        }
        return false;
    }

    private static boolean isSameUser(Authentication authentication, String issuer, String subject) {
        CurrentUser user = CurrentUser.from(authentication);
        return user.issuer().equals(issuer) && user.subject().equals(subject);
    }

    /** One session as the caller may see it; {@code id} is an opaque hash, never the session id. */
    public record SessionView(String id, Instant createdAt, Instant lastUsedAt, Instant expiresAt, boolean current) {

        static SessionView of(Session session, @Nullable String currentSessionId, Duration sessionMaxAge) {
            String sessionId = session.getId();
            Instant createdAt = session.getCreationTime();
            Instant lastUsedAt = session.getLastAccessedTime();
            Instant expiresAt = expiry(lastUsedAt, session.getMaxInactiveInterval(), createdAt, sessionMaxAge);
            boolean current = Objects.equals(sessionId, currentSessionId);
            return new SessionView(idOf(session), createdAt, lastUsedAt, expiresAt, current);
        }

        static String idOf(Session session) {
            String sessionId = session.getId();
            return TokenSecrets.hash(sessionId).substring(0, OPAQUE_ID_LENGTH);
        }

        private static Instant expiry(
                Instant lastUsedAt, Duration maxInactiveInterval, Instant createdAt, Duration sessionMaxAge) {
            Instant inactivityExpiry = lastUsedAt.plus(maxInactiveInterval);
            Instant absoluteExpiry = createdAt.plus(sessionMaxAge);
            return inactivityExpiry.isBefore(absoluteExpiry) ? inactivityExpiry : absoluteExpiry;
        }
    }
}
