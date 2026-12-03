package dev.wakey.spaces;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.wakey.audit.AuditLog;
import dev.wakey.security.SecurityProperties;
import dev.wakey.security.session.UserSessions;
import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMembers;
import dev.wakey.spaces.member.SpaceRole;
import dev.wakey.testsupport.AuditActors;
import dev.wakey.testsupport.PostgresIntegrationTest;
import dev.wakey.web.actor.CurrentUser;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;

@Import(SpaceRoleTransactionTest.FailingSessionsConfiguration.class)
class SpaceRoleTransactionTest extends PostgresIntegrationTest {

    private static final String ISSUER = "https://issuer.example.com";

    private static final CurrentUser ADMIN = new CurrentUser(ISSUER, "transaction-admin", true);

    @Test
    void aFailingSessionInvalidationRollsBackTheRoleChange() {
        // given
        SpaceService service = bean(SpaceService.class);
        SpaceMembers members = bean(SpaceMembers.class);
        String slug = uniqueSlug("rollback");
        String subject = uniqueSubject("role-change");
        service.put(ADMIN, slug, "Rollback space", null);
        SpaceView manageable = service.viewForWrite(ADMIN, slug);
        members.addMember(manageable, new SpaceMember(ISSUER, subject, SpaceRole.VIEWER), AuditActors.user(ADMIN));
        CurrentUser member = new CurrentUser(ISSUER, subject, false);

        // when
        Throwable failure = catchThrowable(() -> members.changeRole(
                manageable, new SpaceMember(ISSUER, subject, SpaceRole.EDITOR), AuditActors.user(ADMIN)));
        SpaceView view = service.view(member, slug);

        // then
        assertThat(failure).isInstanceOf(IllegalStateException.class);
        assertThat(view.role()).isEqualTo(SpaceRole.VIEWER);
    }

    private static String uniqueSlug(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String uniqueSubject(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingSessionsConfiguration {

        @Bean
        @Primary
        UserSessions failingUserSessions(
                FindByIndexNameSessionRepository<? extends Session> sessions,
                SecurityProperties properties,
                AuditLog auditLog) {
            return new FailingUserSessions(sessions, properties, auditLog);
        }
    }

    private static final class FailingUserSessions extends UserSessions {

        private FailingUserSessions(
                FindByIndexNameSessionRepository<? extends Session> sessions,
                SecurityProperties properties,
                AuditLog auditLog) {
            super(sessions, properties, auditLog);
        }

        @Override
        public void invalidateAll(String issuer, String subject) {
            throw new IllegalStateException("session store unavailable");
        }
    }
}
