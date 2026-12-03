package dev.wakey.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.wakey.security.auditlog.SecurityAuditAction;
import dev.wakey.spaces.SpaceAuditAction;
import dev.wakey.testsupport.PostgresIntegrationTest;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class AuditLogIntegrationTest extends PostgresIntegrationTest {

    private static final String OBJECT_TYPE = "space";

    private static final String USER_SUBJECT = "fixture-user";

    private static final UUID SPACE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void recordedEntryIsReadBackWithAllFields() {
        // given
        String objectId = uniqueObjectId();
        AuditChange change = change(objectId, Map.of("name", "after"));

        // when
        record(change);
        List<AuditRecord> history = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 10));

        // then
        assertThat(history).hasSize(1);
        AuditRecord stored = history.get(0);
        assertThat(stored.id()).isNotNull();
        assertThat(stored.occurredAt()).isNotNull();
        assertThat(stored.action()).isEqualTo(change.action());
        assertThat(stored.objectType()).isEqualTo(change.objectType());
        assertThat(stored.objectId()).isEqualTo(change.objectId());
        assertThat(stored.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(stored.source()).isEqualTo(AuditSource.API);
        assertThat(stored.actor()).isEqualTo(change.actor());
        assertThat(stored.spaceId()).isEqualTo(change.spaceId());
        assertThat(stored.details()).isEqualTo("{\"name\":\"after\"}");
    }

    @Test
    void recordWithoutATransactionIsRejected() {
        // given
        String objectId = uniqueObjectId();
        AuditChange change = change(objectId, Map.of());

        // when
        Throwable rejection = catchThrowable(() -> auditLog().record(change));
        List<AuditRecord> history = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 10));

        // then
        assertThat(rejection).isInstanceOf(IllegalTransactionStateException.class);
        assertThat(history).isEmpty();
    }

    @Test
    void recordingWithoutATransactionFails() {
        // given
        AuditChange change = change(uniqueObjectId(), Map.of());

        // when
        Throwable rejection = catchThrowable(() -> auditLog().record(change));

        // then
        assertThat(rejection).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void rolledBackChangeLeavesNoEntry() {
        // given
        String objectId = uniqueObjectId();
        AuditChange change = change(objectId, Map.of());
        TransactionTemplate template = transactionTemplate();

        // when
        template.executeWithoutResult(status -> {
            auditLog().record(change);
            status.setRollbackOnly();
        });
        List<AuditRecord> history = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 10));

        // then
        assertThat(history).isEmpty();
    }

    @Test
    void historyReturnsOneObjectNewestFirst() {
        // given
        String objectId = uniqueObjectId();
        recordStep(objectId, 1);
        recordStep(objectId, 2);
        recordStep(objectId, 3);

        // when
        List<AuditRecord> history = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 10));

        // then
        assertThat(history)
                .extracting(AuditRecord::details)
                .containsExactly("{\"step\":3}", "{\"step\":2}", "{\"step\":1}");
    }

    @Test
    void historyResumesAfterACursor() {
        // given
        String objectId = uniqueObjectId();
        recordStep(objectId, 1);
        recordStep(objectId, 2);
        recordStep(objectId, 3);
        recordStep(objectId, 4);
        recordStep(objectId, 5);

        // when
        List<AuditRecord> firstPage = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 2));
        AuditRecord lastOfFirstPage = firstPage.get(1);
        Instant occurredAt = lastOfFirstPage.occurredAt();
        UUID id = lastOfFirstPage.id();
        AuditCursor cursor = new AuditCursor(occurredAt, id);
        List<AuditRecord> secondPage = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(cursor, 10));

        // then
        assertThat(firstPage).extracting(AuditRecord::details).containsExactly("{\"step\":5}", "{\"step\":4}");
        assertThat(secondPage)
                .extracting(AuditRecord::details)
                .containsExactly("{\"step\":3}", "{\"step\":2}", "{\"step\":1}");
    }

    @Test
    void entriesCannotBeChangedThroughThePort() {
        // when
        Set<String> methodNames = Arrays.stream(AuditLog.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(Method::getName)
                .collect(Collectors.toSet());

        // then
        assertThat(methodNames).containsExactlyInAnyOrder("record", "recordSecurityEvent", "history");
    }

    @Test
    void deniedOutcomeIsStored() {
        // given
        String objectId = uniqueObjectId();
        AuditChange event = securityEvent(objectId, Map.of("reason", "missing role"));

        // when
        auditLog().recordSecurityEvent(event, AuditOutcome.DENIED, AuditSource.API);
        List<AuditRecord> history = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 10));

        // then
        assertThat(history).hasSize(1);
        AuditRecord stored = history.get(0);
        assertThat(stored.outcome()).isEqualTo(AuditOutcome.DENIED);
        assertThat(stored.action()).isEqualTo(SecurityAuditAction.ACCESS_DENIED.getCode());
    }

    @Test
    void auditHistoryIsScopedBySpace() {
        // given
        UUID ownSpace = UUID.randomUUID();
        UUID foreignSpace = UUID.randomUUID();
        String objectId = uniqueObjectId();
        recordSpace(ownSpace, objectId, "own");
        recordSpace(foreignSpace, objectId, "foreign");
        recordSpace(null, objectId, "none");

        // when
        List<AuditRecord> own = auditLog().history(ownSpace, OBJECT_TYPE, objectId, page(null, 10));
        List<AuditRecord> foreign = auditLog().history(foreignSpace, OBJECT_TYPE, objectId, page(null, 10));
        List<AuditRecord> withoutSpace = auditLog().history(null, OBJECT_TYPE, objectId, page(null, 10));

        // then
        assertThat(own).extracting(AuditRecord::details).containsExactly("{\"space\":\"own\"}");
        assertThat(foreign).extracting(AuditRecord::details).containsExactly("{\"space\":\"foreign\"}");
        assertThat(withoutSpace).extracting(AuditRecord::details).containsExactly("{\"space\":\"none\"}");
    }

    @Test
    void historyIsScopedToTheGivenSpace() {
        // given
        UUID ownSpace = UUID.randomUUID();
        UUID foreignSpace = UUID.randomUUID();
        String objectId = uniqueObjectId();
        recordSpace(ownSpace, objectId, "own");
        recordSpace(foreignSpace, objectId, "foreign");

        // when
        List<AuditRecord> own = auditLog().history(ownSpace, OBJECT_TYPE, objectId, page(null, 10));

        // then
        assertThat(own).extracting(AuditRecord::details).containsExactly("{\"space\":\"own\"}");
    }

    @Test
    void detailsLongerThanTheLimitAreRejected() {
        // given
        String details = "x".repeat(AuditLog.MAX_DETAILS_LENGTH + 1);
        AuditChange event = securityEvent(uniqueObjectId(), Map.of("text", details));

        // when
        Throwable rejection =
                catchThrowable(() -> auditLog().recordSecurityEvent(event, AuditOutcome.DENIED, AuditSource.API));

        // then
        assertThat(rejection).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAuditEventCannotBeUpdatedOrDeleted() {
        // given
        String objectId = uniqueObjectId();
        AuditChange entry = change(objectId, Map.of());
        record(entry);
        List<AuditRecord> recorded = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 10));
        UUID id = recorded.getFirst().id();

        // when
        Throwable update = catchThrowable(() -> jdbc().sql("UPDATE audit_event SET action = :action WHERE id = :id")
                .param("action", "changed")
                .param("id", id)
                .update());
        Throwable delete = catchThrowable(() -> jdbc().sql("DELETE FROM audit_event WHERE id = :id")
                .param("id", id)
                .update());

        // then
        assertThat(update).isInstanceOf(DataAccessException.class);
        assertThat(delete).isInstanceOf(DataAccessException.class);
        List<AuditRecord> history = auditLog().history(SPACE_ID, OBJECT_TYPE, objectId, page(null, 10));
        assertThat(history).hasSize(1);
    }

    private AuditLog auditLog() {
        return bean(AuditLog.class);
    }

    private void record(AuditChange change) {
        TransactionTemplate template = transactionTemplate();
        template.executeWithoutResult(status -> auditLog().record(change));
    }

    private void recordStep(String objectId, int step) {
        Map<String, Object> details = Map.of("step", step);
        record(change(objectId, details));
    }

    private void recordSpace(@Nullable UUID spaceId, String objectId, String value) {
        Map<String, Object> details = Map.of("space", value);
        record(changeFor(spaceId, objectId, details));
    }

    private TransactionTemplate transactionTemplate() {
        PlatformTransactionManager manager = bean(PlatformTransactionManager.class);
        return new TransactionTemplate(manager);
    }

    private static AuditChange change(String objectId, Map<String, ?> details) {
        return changeFor(SPACE_ID, objectId, details);
    }

    private static AuditChange changeFor(@Nullable UUID spaceId, String objectId, Map<String, ?> details) {
        AuditTarget target = new AuditTarget(SpaceAuditAction.SPACE_PUT.getCode(), OBJECT_TYPE, objectId, spaceId);
        return AuditChange.success(target, new AuditActor(USER_SUBJECT, ActorKind.USER), details);
    }

    private static AuditChange securityEvent(String objectId, Map<String, ?> details) {
        return new AuditChange(
                SecurityAuditAction.ACCESS_DENIED.getCode(),
                OBJECT_TYPE,
                objectId,
                SPACE_ID,
                new AuditActor(USER_SUBJECT, ActorKind.TOKEN),
                details);
    }

    private static AuditPage page(@Nullable AuditCursor after, int limit) {
        return new AuditPage(after, limit);
    }

    private static String uniqueObjectId() {
        return UUID.randomUUID().toString();
    }
}
