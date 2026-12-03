package dev.wakey.security.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.session.MapSession;

class UserSessionsTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private static final Duration ABSOLUTE_MAX_AGE = Duration.ofHours(12);

    private static final Duration MAX_INACTIVE_INTERVAL = Duration.ofMinutes(30);

    private static final Duration ACTIVE_FOR = Duration.ofHours(11).plusMinutes(50);

    @Test
    void theSessionExpiryHonoursTheAbsoluteMaxAge() {
        // given
        MapSession session = new MapSession("session-id");
        session.setCreationTime(CREATED_AT);
        Instant lastUsedAt = CREATED_AT.plus(ACTIVE_FOR);
        session.setLastAccessedTime(lastUsedAt);
        session.setMaxInactiveInterval(MAX_INACTIVE_INTERVAL);

        // when
        UserSessions.SessionView view = UserSessions.SessionView.of(session, "session-id", ABSOLUTE_MAX_AGE);

        // then
        assertThat(view.createdAt()).isEqualTo(CREATED_AT);
        assertThat(view.lastUsedAt()).isEqualTo(lastUsedAt);
        assertThat(view.expiresAt()).isEqualTo(CREATED_AT.plus(ABSOLUTE_MAX_AGE));
        assertThat(view.current()).isTrue();
    }
}
