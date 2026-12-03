package dev.wakey.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import dev.wakey.audit.AuditActor;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditOutcome;
import dev.wakey.audit.AuditPage;
import dev.wakey.audit.AuditRecord;
import dev.wakey.audit.AuditSource;
import dev.wakey.security.auditlog.SecurityAuditAction;
import dev.wakey.spaces.Space;
import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.SpaceView;
import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMembers;
import dev.wakey.spaces.member.SpaceRole;
import dev.wakey.testsupport.AuditActors;
import dev.wakey.testsupport.SecurityIntegrationTest;
import dev.wakey.tokens.ApiTokens;
import dev.wakey.tokens.CreatedToken;
import dev.wakey.tokens.TokenOptions;
import dev.wakey.tokens.TokenOwner;
import dev.wakey.tokens.TokenScope;
import dev.wakey.web.actor.CurrentUser;
import dev.wakey.web.error.CommonError;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class MySessionsIntegrationTest extends SecurityIntegrationTest {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private static final String ISSUER = "https://issuer.example.com";

    private static final String SESSIONS = "/api/v1/me/sessions";

    private static final String SESSION_COOKIE_NAME = "SESSION";

    private static final String SESSION_COOKIE_PREFIX = SESSION_COOKIE_NAME + "=";

    private static final String ERROR_MEDIA_TYPE = "application/problem+json";

    private static final String SESSION_OBJECT_TYPE = "session";

    private static final CurrentUser ADMIN = new CurrentUser(ISSUER, "fixture-admin", true);

    @Test
    void aUserListsOnlyTheirOwnSessions() throws Exception {
        // given
        String alice = uniqueSubject("alice");
        String bob = uniqueSubject("bob");
        Cookie aliceCookie = login(alice);
        login(alice);
        login(bob);

        // when
        MvcResult result = listSessions(aliceCookie);

        // then
        JsonNode items = jsonOf(result);
        int status = statusOf(result);
        assertThat(status).isEqualTo(200);
        assertThat(items.size()).isEqualTo(2);
    }

    @Test
    void theCurrentSessionIsMarked() throws Exception {
        // given
        String subject = uniqueSubject("current");
        Cookie currentCookie = login(subject);
        login(subject);

        // when
        MvcResult result = listSessions(currentCookie);

        // then
        JsonNode items = jsonOf(result);
        long marked = countCurrent(items);
        assertThat(statusOf(result)).isEqualTo(200);
        assertThat(items.size()).isEqualTo(2);
        assertThat(marked).isEqualTo(1);
    }

    @Test
    void revokingASessionEndsIt() throws Exception {
        // given
        String subject = uniqueSubject("revoke");
        Cookie currentCookie = login(subject);
        login(subject);
        String otherId = otherIdOf(currentCookie);

        // when
        MvcResult revoked = revokeSession(currentCookie, otherId);
        MvcResult listed = listSessions(currentCookie);

        // then
        JsonNode items = jsonOf(listed);
        assertThat(statusOf(revoked)).isEqualTo(204);
        assertThat(statusOf(listed)).isEqualTo(200);
        assertThat(items.size()).isEqualTo(1);
        assertThat(countCurrent(items)).isEqualTo(1);
        assertThat(sessionCount(subject)).isEqualTo(1);
    }

    @Test
    void revokingAnotherUsersSessionIsNotFound() throws Exception {
        // given
        String alice = uniqueSubject("other-alice");
        String bob = uniqueSubject("other-bob");
        Cookie aliceCookie = login(alice);
        Cookie bobCookie = login(bob);
        String bobId = firstIdOf(bobCookie);

        // when
        MvcResult result = revokeSession(aliceCookie, bobId);

        // then
        JsonNode body = jsonOf(result);
        String code = body.path("code").asString();
        assertThat(statusOf(result)).isEqualTo(404);
        assertThat(contentTypeOf(result)).isEqualTo(ERROR_MEDIA_TYPE);
        assertThat(code).isEqualTo(CommonError.NOT_FOUND.getCode());
        assertThat(sessionCount(bob)).isEqualTo(1);
    }

    @Test
    void revokingASessionIsAudited() throws Exception {
        // given
        String subject = uniqueSubject("audit-revoke");
        Cookie currentCookie = login(subject);
        login(subject);
        String otherId = otherIdOf(currentCookie);

        // when
        MvcResult result = revokeSession(currentCookie, otherId);
        AuditRecord entry = singleRevocation(subject, SecurityAuditAction.SESSION_REVOKED);

        // then
        JsonNode details = detailsOf(entry);
        String issuer = details.path("issuer").asString();
        int ended = details.path("ended").asInt();
        assertThat(statusOf(result)).isEqualTo(204);
        assertThat(entry.action()).isEqualTo(SecurityAuditAction.SESSION_REVOKED.getCode());
        assertThat(entry.objectType()).isEqualTo(SESSION_OBJECT_TYPE);
        assertThat(entry.objectId()).isEqualTo(subject);
        assertThat(entry.actor()).isEqualTo(AuditActor.of(subject, false));
        assertThat(entry.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(entry.source()).isEqualTo(AuditSource.UI);
        assertThat(issuer).isEqualTo(ISSUER);
        assertThat(ended).isEqualTo(1);
    }

    @Test
    void revokingAnUnknownSessionIsNotAudited() throws Exception {
        // given
        String subject = uniqueSubject("audit-unknown");
        Cookie currentCookie = login(subject);
        String unknownId = "unknown-" + UUID.randomUUID();

        // when
        MvcResult result = revokeSession(currentCookie, unknownId);
        List<AuditRecord> entries = revocationsOf(subject, SecurityAuditAction.SESSION_REVOKED);

        // then
        assertThat(statusOf(result)).isEqualTo(404);
        assertThat(entries).isEmpty();
    }

    @Test
    void logoutEverywhereIsAudited() throws Exception {
        // given
        String subject = uniqueSubject("audit-everywhere");
        Cookie currentCookie = login(subject);
        login(subject);
        login(subject);

        // when
        MvcResult result = revokeAllSessions(currentCookie);
        AuditRecord entry = singleRevocation(subject, SecurityAuditAction.OTHER_SESSIONS_REVOKED);

        // then
        JsonNode details = detailsOf(entry);
        String issuer = details.path("issuer").asString();
        int ended = details.path("ended").asInt();
        assertThat(statusOf(result)).isEqualTo(204);
        assertThat(entry.action()).isEqualTo(SecurityAuditAction.OTHER_SESSIONS_REVOKED.getCode());
        assertThat(entry.objectType()).isEqualTo(SESSION_OBJECT_TYPE);
        assertThat(entry.objectId()).isEqualTo(subject);
        assertThat(entry.actor()).isEqualTo(AuditActor.of(subject, false));
        assertThat(entry.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(issuer).isEqualTo(ISSUER);
        assertThat(ended).isEqualTo(2);
    }

    @Test
    void logoutEverywhereKeepsOnlyTheCurrentSession() throws Exception {
        // given
        String subject = uniqueSubject("everywhere");
        String stranger = uniqueSubject("stranger");
        Cookie currentCookie = login(subject);
        login(subject);
        login(subject);
        login(stranger);

        // when
        MvcResult result = revokeAllSessions(currentCookie);
        MvcResult listed = listSessions(currentCookie);

        // then
        JsonNode items = jsonOf(listed);
        assertThat(statusOf(result)).isEqualTo(204);
        assertThat(statusOf(listed)).isEqualTo(200);
        assertThat(items.size()).isEqualTo(1);
        assertThat(countCurrent(items)).isEqualTo(1);
        assertThat(sessionCount(subject)).isEqualTo(1);
        assertThat(sessionCount(stranger)).isEqualTo(1);
    }

    @Test
    void anApiTokenCannotManageSessions() throws Exception {
        // given
        String subject = uniqueSubject("token");
        login(subject);
        CreatedToken token = createToken(subject);

        // when
        MvcResult listed = listWithToken(token);
        MvcResult revokedOne = revokeWithToken(token);
        MvcResult revokedAll = revokeAllWithToken(token);

        // then
        assertThat(statusOf(listed)).isEqualTo(403);
        assertThat(statusOf(revokedOne)).isEqualTo(403);
        assertThat(statusOf(revokedAll)).isEqualTo(403);
        String insufficientScope = CommonError.INSUFFICIENT_SCOPE.getCode();
        assertThat(codeOf(listed)).isEqualTo(insufficientScope);
        assertThat(codeOf(revokedOne)).isEqualTo(insufficientScope);
        assertThat(codeOf(revokedAll)).isEqualTo(insufficientScope);
        assertThat(sessionCount(subject)).isEqualTo(1);
    }

    @Test
    void theSessionListNeverExposesTheSessionId() throws Exception {
        // given
        String subject = uniqueSubject("opaque");
        Cookie currentCookie = login(subject);
        login(subject);

        // when
        MvcResult result = listSessions(currentCookie);

        // then
        JsonNode items = jsonOf(result);
        String body = result.getResponse().getContentAsString();
        List<String> ids = idsOf(items);
        List<String> sessionIds = sessionIdsOf(subject);
        assertThat(statusOf(result)).isEqualTo(200);
        assertThat(ids).hasSize(2);
        assertThat(ids).doesNotContainAnyElementsOf(sessionIds);
        for (String sessionId : sessionIds) {
            assertThat(body).doesNotContain(sessionId);
        }
    }

    private String otherIdOf(Cookie cookie) throws Exception {
        MvcResult result = listSessions(cookie);
        JsonNode items = jsonOf(result);
        return otherItem(items).path("id").asString();
    }

    private String firstIdOf(Cookie cookie) throws Exception {
        MvcResult result = listSessions(cookie);
        JsonNode items = jsonOf(result);
        assertThat(items.size()).isEqualTo(1);
        return itemOf(items, 0).path("id").asString();
    }

    private Cookie login(String subject) throws Exception {
        var login = oidcLogin().idToken(token -> token.subject(subject).issuer(ISSUER));
        MockHttpServletRequestBuilder request =
                get(SessionLoginEndpoint.TEST_LOGIN).with(login);
        MvcResult result = mockMvc().perform(request).andReturn();
        assertThat(statusOf(result)).isEqualTo(200);
        return sessionCookie(result);
    }

    private static Cookie sessionCookie(MvcResult result) {
        for (String header : result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)) {
            if (header.startsWith(SESSION_COOKIE_PREFIX)) {
                String pair = header.split(";", 2)[0];
                String value = pair.substring(SESSION_COOKIE_PREFIX.length());
                return new Cookie(SESSION_COOKIE_NAME, unquote(value));
            }
        }
        throw new AssertionError("No session cookie");
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private MvcResult listSessions(Cookie cookie) throws Exception {
        MockHttpServletRequestBuilder request = withCookie(get(SESSIONS), cookie);
        return mockMvc().perform(request).andReturn();
    }

    private MvcResult revokeSession(Cookie cookie, String id) throws Exception {
        MockHttpServletRequestBuilder deletion = delete(SESSIONS + "/" + id).with(csrf());
        MockHttpServletRequestBuilder request = withCookie(deletion, cookie);
        return mockMvc().perform(request).andReturn();
    }

    private MvcResult revokeAllSessions(Cookie cookie) throws Exception {
        MockHttpServletRequestBuilder deletion = delete(SESSIONS).with(csrf());
        MockHttpServletRequestBuilder request = withCookie(deletion, cookie);
        return mockMvc().perform(request).andReturn();
    }

    private MvcResult listWithToken(CreatedToken token) throws Exception {
        MockHttpServletRequestBuilder request = withToken(get(SESSIONS), token);
        return mockMvc().perform(request).andReturn();
    }

    private MvcResult revokeWithToken(CreatedToken token) throws Exception {
        MockHttpServletRequestBuilder request = withToken(delete(SESSIONS + "/anything"), token);
        return mockMvc().perform(request).andReturn();
    }

    private MvcResult revokeAllWithToken(CreatedToken token) throws Exception {
        MockHttpServletRequestBuilder request = withToken(delete(SESSIONS), token);
        return mockMvc().perform(request).andReturn();
    }

    private static JsonNode otherItem(JsonNode items) {
        for (JsonNode item : items) {
            if (!item.path("current").asBoolean()) {
                return item;
            }
        }
        throw new AssertionError("No other session");
    }

    private static JsonNode itemOf(JsonNode items, int index) {
        return Objects.requireNonNull(items.get(index));
    }

    private static long countCurrent(JsonNode items) {
        long current = 0;
        for (JsonNode item : items) {
            if (item.path("current").asBoolean()) {
                current++;
            }
        }
        return current;
    }

    private static List<String> idsOf(JsonNode items) {
        List<String> ids = new ArrayList<>();
        for (JsonNode item : items) {
            String id = item.path("id").asString();
            ids.add(id);
        }
        return ids;
    }

    private CreatedToken createToken(String subject) {
        SpaceMembers members = bean(SpaceMembers.class);
        String slug = "token-" + UUID.randomUUID().toString().substring(0, 8);
        SpaceService spaces = bean(SpaceService.class);
        Space space = spaces.put(ADMIN, slug, "Token space", null).space();
        SpaceView view = spaces.viewForWrite(ADMIN, space.slug());
        members.addMember(view, new SpaceMember(ISSUER, subject, SpaceRole.EDITOR), AuditActors.user(ADMIN));
        TokenOwner owner = new TokenOwner(ISSUER, subject);
        TokenOptions options = new TokenOptions(TokenScope.WRITE, null);
        return bean(ApiTokens.class).create(owner, space.slug(), "sessions", options);
    }

    private int sessionCount(String subject) {
        return sessionsOf(subject).size();
    }

    private List<String> sessionIdsOf(String subject) {
        List<String> ids = new ArrayList<>();
        for (Session session : sessionsOf(subject)) {
            ids.add(session.getId());
        }
        return ids;
    }

    private List<Session> sessionsOf(String subject) {
        JdbcIndexedSessionRepository repository = bean(JdbcIndexedSessionRepository.class);
        var sessions = repository.findByPrincipalName(subject);
        return List.copyOf(sessions.values());
    }

    private static MockHttpServletRequestBuilder withCookie(MockHttpServletRequestBuilder request, Cookie cookie) {
        return request.cookie(cookie);
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, CreatedToken token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token.secret());
    }

    private static String codeOf(MvcResult result) throws Exception {
        return jsonOf(result).path("code").asString();
    }

    private static String contentTypeOf(MvcResult result) {
        String contentType = result.getResponse().getContentType();
        return Objects.requireNonNull(contentType);
    }

    private static int statusOf(MvcResult result) {
        return result.getResponse().getStatus();
    }

    private static JsonNode jsonOf(MvcResult result) throws Exception {
        String content = result.getResponse().getContentAsString();
        return MAPPER.readTree(content);
    }

    private static JsonNode detailsOf(AuditRecord entry) {
        return MAPPER.readTree(entry.details());
    }

    private AuditRecord singleRevocation(String subject, SecurityAuditAction action) {
        List<AuditRecord> entries = revocationsOf(subject, action);
        assertThat(entries).hasSize(1);
        return entries.getFirst();
    }

    private List<AuditRecord> revocationsOf(String subject, SecurityAuditAction action) {
        AuditPage page = new AuditPage(null, 20);
        List<AuditRecord> history = bean(AuditLog.class).history(null, SESSION_OBJECT_TYPE, subject, page);
        return history.stream()
                .filter(record -> record.action().equals(action.getCode()))
                .toList();
    }

    private static String uniqueSubject(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    @TestConfiguration
    static class SessionLoginConfiguration {

        @Bean
        SessionLoginEndpoint sessionLoginEndpoint() {
            return new SessionLoginEndpoint();
        }
    }

    /** Creates a real Spring Session from the authenticated caller so a test can reuse its cookie. */
    @RestController
    static final class SessionLoginEndpoint {

        private static final String TEST_LOGIN = "/api/v1/test-login";

        @GetMapping(TEST_LOGIN)
        void login(HttpServletRequest request) {
            Authentication authentication = Objects.requireNonNull((Authentication) request.getUserPrincipal());
            SecurityContextImpl context = new SecurityContextImpl(authentication);
            request.getSession(true)
                    .setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        }
    }
}
