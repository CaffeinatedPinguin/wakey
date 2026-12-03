package dev.wakey.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import dev.wakey.audit.AuditChange;
import dev.wakey.audit.AuditLog;
import dev.wakey.audit.AuditOutcome;
import dev.wakey.audit.AuditSource;
import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMembers;
import dev.wakey.spaces.member.SpaceRole;
import dev.wakey.testsupport.AuditActors;
import dev.wakey.testsupport.SecurityIntegrationTest;
import dev.wakey.tokens.TokenError;
import dev.wakey.web.actor.CurrentUser;
import dev.wakey.web.error.CommonError;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A failing audit write never changes the status or the body of a denied request. */
class FailingAuditWriteIntegrationTest extends SecurityIntegrationTest {

    private static final String ISSUER = "https://issuer.example.com";

    private static final String SPACES = "/api/v1/spaces";

    private static final CurrentUser ADMIN = new CurrentUser(ISSUER, "fixture-admin", true);

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    @MockitoBean
    private AuditLog auditLog;

    @Test
    void aFailingAuditWriteKeepsTheDeniedStatus() throws Exception {
        // given
        doThrow(new DataAccessResourceFailureException("audit is down"))
                .when(auditLog)
                .recordSecurityEvent(any(AuditChange.class), any(AuditOutcome.class), any(AuditSource.class));
        String subject = "failing-audit-" + UUID.randomUUID();
        String slug = "failing-audit-" + UUID.randomUUID().toString().substring(0, 8);
        SpaceService spaces = bean(SpaceService.class);
        spaces.put(ADMIN, slug, "Failing audit", null);
        bean(SpaceMembers.class)
                .addMember(
                        spaces.viewForWrite(ADMIN, slug),
                        new SpaceMember(ISSUER, subject, SpaceRole.VIEWER),
                        AuditActors.user(ADMIN));
        MockHttpServletRequestBuilder denial = delete(SPACES + "/" + slug + "/checks/" + UUID.randomUUID())
                .with(login(subject))
                .with(csrf());
        MockHttpServletRequestBuilder invalid =
                get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer wk_not-a-real-token");

        // when
        MvcResult denialResult = mockMvc().perform(denial).andReturn();
        MvcResult invalidResult = mockMvc().perform(invalid).andReturn();

        // then
        int denialStatus = denialResult.getResponse().getStatus();
        int invalidStatus = invalidResult.getResponse().getStatus();
        assertThat(denialStatus).isEqualTo(403);
        assertThat(codeOf(denialResult)).isEqualTo(CommonError.FORBIDDEN.getCode());
        assertThat(invalidStatus).isEqualTo(401);
        assertThat(codeOf(invalidResult)).isEqualTo(TokenError.INVALID_TOKEN.getCode());
    }

    private static RequestPostProcessor login(String subject) {
        return oidcLogin().idToken(token -> token.subject(subject).issuer(ISSUER));
    }

    private static String codeOf(MvcResult result) throws Exception {
        String content = result.getResponse().getContentAsString();
        JsonNode body = MAPPER.readTree(content);
        return body.path("code").asString();
    }
}
