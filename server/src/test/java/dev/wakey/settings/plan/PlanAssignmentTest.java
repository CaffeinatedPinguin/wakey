package dev.wakey.settings.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.wakey.settings.SettingAudit;
import dev.wakey.settings.definition.SettingError;
import dev.wakey.settings.internal.PlanCatalog;
import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.SpaceView;
import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMembers;
import dev.wakey.spaces.member.SpaceRole;
import dev.wakey.testsupport.AuditActors;
import dev.wakey.testsupport.PostgresIntegrationTest;
import dev.wakey.web.actor.CurrentUser;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class PlanAssignmentTest extends PostgresIntegrationTest {

    private static final String ISSUER = "https://issuer.example.com";

    private static final CurrentUser ADMIN = new CurrentUser(ISSUER, "plan-admin", true);

    @Test
    void assigningAPlanChecksTheAdminRuleOnce() {
        // given a member who is not an application Admin
        SpaceService spaces = bean(SpaceService.class);
        String slug = uniqueSlug("plan-once");
        spaces.put(ADMIN, slug, "Plan once", null);
        bean(SpaceMembers.class)
                .addMember(
                        spaces.viewForWrite(ADMIN, slug),
                        new SpaceMember(ISSUER, "plan-editor", SpaceRole.EDITOR),
                        AuditActors.user(ADMIN));
        CurrentUser editor = new CurrentUser(ISSUER, "plan-editor", false);

        // when the resolver reads the space for the Admin-only write
        Throwable rejected = catchThrowable(() -> spaces.viewForAdmin(editor, slug));

        // then a non-admin is rejected before the use case resolves the plan name
        assertThat(rejected).isInstanceOf(ApiException.class);
        assertThat(((ApiException) rejected).getErrorCode()).isEqualTo(CommonError.FORBIDDEN);
        assertDelegatesTheAssignmentToTheSpaceWriter();
    }

    @Test
    void anUnknownPlanLeavesNoAssignmentLog(CapturedOutput output) {
        // given
        SpaceService spaces = bean(SpaceService.class);
        PlanAssignment assignments = bean(PlanAssignment.class);
        String slug = uniqueSlug("unknown-plan");
        spaces.put(ADMIN, slug, "Unknown plan", null);
        SpaceView view = spaces.viewForAdmin(ADMIN, slug);

        // when
        Throwable rejected = catchThrowable(() -> assignments.assign(view, "missing-plan", AuditActors.user(ADMIN)));

        // then an unknown plan is a domain error and nothing was assigned or logged
        assertThat(rejected).isInstanceOf(ApiException.class);
        assertThat(((ApiException) rejected).getErrorCode()).isEqualTo(SettingError.UNKNOWN_PLAN);
        assertThat(output.getAll()).doesNotContain("Assigned plan");
    }

    private static void assertDelegatesTheAssignmentToTheSpaceWriter() {
        SpaceService writer = mock(SpaceService.class);
        PlanCatalog plans = mock(PlanCatalog.class);
        PlanAssignment assignments = new PlanAssignment(writer, plans, mock(SettingAudit.class));
        CurrentUser editor = new CurrentUser(ISSUER, "plan-editor", false);
        SpaceView view = mock(SpaceView.class);
        when(view.planName()).thenReturn(null);
        when(plans.nameOrDefault(null)).thenReturn("small");

        assignments.assign(view, "small", AuditActors.user(editor));

        verify(writer).assignPlan(view, "small");
    }

    private static String uniqueSlug(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
