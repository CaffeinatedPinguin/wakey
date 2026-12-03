package dev.wakey.tokens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.SpaceView;
import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMemberId;
import dev.wakey.spaces.member.SpaceMembers;
import dev.wakey.spaces.member.SpaceRole;
import dev.wakey.testsupport.AuditActors;
import dev.wakey.testsupport.PostgresIntegrationTest;
import dev.wakey.tokens.internal.TokenRepository;
import dev.wakey.tokens.internal.TokenStore;
import dev.wakey.web.actor.CurrentUser;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

@Import(MemberRemovalRollbackIntegrationTest.FailingTokenStoreConfiguration.class)
class MemberRemovalRollbackIntegrationTest extends PostgresIntegrationTest {

    private static final String ISSUER = "https://issuer.example.com";

    private static final CurrentUser ADMIN = new CurrentUser(ISSUER, "rollback-admin", true);

    @Test
    void aFailedRevocationKeepsTheMembership() {
        // given
        SpaceService service = bean(SpaceService.class);
        SpaceMembers members = bean(SpaceMembers.class);
        String slug = uniqueSlug("rollback");
        String subject = uniqueSubject("removed");
        service.put(ADMIN, slug, "Rollback space", null);
        SpaceView manageable = service.viewForWrite(ADMIN, slug);
        members.addMember(manageable, new SpaceMember(ISSUER, subject, SpaceRole.VIEWER), AuditActors.user(ADMIN));
        CurrentUser member = new CurrentUser(ISSUER, subject, false);

        // when
        Throwable failure = catchThrowable(
                () -> members.removeMember(manageable, new SpaceMemberId(ISSUER, subject), AuditActors.user(ADMIN)));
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
    static class FailingTokenStoreConfiguration {

        @Bean
        @Primary
        TokenStore failingTokenStore(TokenRepository tokenRows, JdbcAggregateTemplate aggregates) {
            return new FailingTokenStore(tokenRows, aggregates);
        }
    }

    static class FailingTokenStore extends TokenStore {

        FailingTokenStore(TokenRepository tokenRows, JdbcAggregateTemplate aggregates) {
            super(tokenRows, aggregates);
        }

        @Override
        public int revokeAll(UUID spaceId, String ownerIssuer, String ownerSubject, Instant now) {
            throw new IllegalStateException("token store unavailable");
        }
    }
}
