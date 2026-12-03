package dev.wakey.checks.internal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.audit.AuditActor;
import dev.wakey.checks.Check;
import dev.wakey.checks.CheckDraft;
import dev.wakey.checks.CheckService;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.CheckType;
import dev.wakey.checks.domain.CheckStatePolicy;
import dev.wakey.checks.execution.CheckOutcome;
import dev.wakey.checks.execution.CheckResult;
import dev.wakey.checks.execution.CheckResultMessage;
import dev.wakey.checks.execution.CheckResults;
import dev.wakey.checks.execution.ErrorCategory;
import dev.wakey.checks.internal.result.CheckResultConsumer;
import dev.wakey.checks.internal.result.CheckResultConsumerLoop;
import dev.wakey.leadership.LeaderLease;
import dev.wakey.leadership.LeaderLoopRunner;
import dev.wakey.leadership.LeadershipProperties;
import dev.wakey.leadership.LeaseGrant;
import dev.wakey.messaging.MessageQueue;
import dev.wakey.spaces.SpaceService;
import dev.wakey.testsupport.PostgresIntegrationTest;
import dev.wakey.web.actor.CurrentUser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

class CheckResultConsumerIntegrationTest extends PostgresIntegrationTest {

    private static final String ISSUER = "https://issuer.example.com";

    private static final CurrentUser ADMIN = new CurrentUser(ISSUER, "results-admin", true);

    private static final AuditActor ACTOR = AuditActor.of("results-test", false);

    private CheckService checks;

    private CheckResults results;

    private CheckResultConsumer consumer;

    private UUID spaceId;

    @BeforeEach
    void setUp() {
        checks = bean(CheckService.class);
        results = bean(CheckResults.class);
        consumer = bean(CheckResultConsumer.class);
        drainResultsOfEarlierTests();
        SpaceService spaces = bean(SpaceService.class);
        spaceId = spaces.put(ADMIN, uniqueSlug("results"), "Results", null)
                .space()
                .id();
    }

    @Test
    void aPublishedResultIsStoredAndChangesTheState() {
        // given
        Check check = createCheck("published");
        UUID id = check.id();
        Instant checkedAt = instant("2026-01-01T00:00:00Z");

        // when
        publish(id, result(CheckState.UP, null, checkedAt));
        consumer.consumeBatch();

        // then
        Check read = checks.get(spaceId, id);
        CheckResult latest = checks.latest(id).orElseThrow();
        List<IntervalRow> intervals = intervalRows(id);
        assertThat(read.state()).isEqualTo(CheckState.UP);
        assertThat(latest.state()).isEqualTo(CheckState.UP);
        assertThat(latest.locationId()).isEqualTo(CheckResult.SERVER_LOCATION);
        assertThat(intervals).hasSize(1);
    }

    @Test
    void aRepeatedMessageIsStoredOnce() {
        // given
        Check check = createCheck("repeated");
        UUID id = check.id();
        CheckResult result = result(CheckState.UP, null, instant("2026-01-01T00:00:00Z"));
        publish(id, result);
        publish(id, result);

        // when
        consumer.consumeBatch();

        // then
        Check read = checks.get(spaceId, id);
        List<IntervalRow> intervals = intervalRows(id);
        assertThat(resultCount(id)).isEqualTo(1L);
        assertThat(intervals).hasSize(1);
        assertThat(read.state()).isEqualTo(CheckState.UP);
    }

    @Test
    void theSameMessageTwiceStoresOneResult() {
        // given
        Check check = createCheck("same-message");
        CheckResult result =
                new CheckResult("eu", instant("2026-01-01T00:00:00Z"), CheckState.UP, null, 200, 5, "HTTP/2", "{}");
        publish(check.id(), result);
        publish(check.id(), result);

        // when
        int stored = consumer.consumeBatch();

        // then
        assertThat(stored).isEqualTo(1);
        long results = resultCount(check.id());
        assertThat(results).isEqualTo(1L);
    }

    @Test
    void twoLocationsWithTheSameTimeStoreTwoResults() {
        // given
        Check check = createCheck("two-locations");
        Instant checkedAt = instant("2026-01-01T00:00:00Z");
        CheckResult europe = new CheckResult("eu", checkedAt, CheckState.UP, null, 200, 5, "HTTP/2", "{}");
        CheckResult america = new CheckResult("us", checkedAt, CheckState.UP, null, 200, 5, "HTTP/2", "{}");
        publish(check.id(), europe);
        publish(check.id(), america);

        // when
        int stored = consumer.consumeBatch();

        // then
        assertThat(stored).isEqualTo(2);
        long results = resultCount(check.id());
        assertThat(results).isEqualTo(2L);
    }

    @Test
    void aResultOfADeletedCheckIsSkipped() {
        // given
        Check deleted = createCheck("deleted");
        Check kept = createCheck("kept");
        Instant checkedAt = instant("2026-01-01T00:00:00Z");
        publish(deleted.id(), result(CheckState.UP, null, checkedAt));
        checks.delete(spaceId, deleted.id(), ACTOR);
        publish(kept.id(), result(CheckState.UP, null, checkedAt));

        // when
        int stored = consumer.consumeBatch();
        int drained = consumer.consumeBatch();

        // then
        assertThat(stored).isEqualTo(1);
        assertThat(drained).isZero();
        long keptResults = resultCount(kept.id());
        Check keptAfter = checks.get(spaceId, kept.id());
        assertThat(keptResults).isEqualTo(1L);
        assertThat(keptAfter.state()).isEqualTo(CheckState.UP);
    }

    @Test
    void theResultMessageMatchesItsPinnedJson() throws Exception {
        // given
        ObjectMapper mapper = bean(ObjectMapper.class);
        UUID checkId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID resultSpaceId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        CheckResult result =
                new CheckResult("eu", instant("2026-01-01T00:00:00Z"), CheckState.UP, null, 200, 5, "HTTP/2", "{}");
        CheckResultMessage message = new CheckResultMessage(CheckResultMessage.VERSION, checkId, resultSpaceId, result);
        String pinned = readPinnedMessage();

        // when
        String actual = mapper.writeValueAsString(message);

        // then
        assertThat(mapper.readTree(actual)).isEqualTo(mapper.readTree(pinned));
    }

    @Test
    void anUnknownMessageVersionIsSkipped() {
        // given
        Check skipped = createCheck("unknown-version");
        Check stored = createCheck("after-unknown-version");
        CheckResult result = result(CheckState.UP, null, instant("2026-01-01T00:00:00Z"));
        CheckResultMessage unknownVersion = new CheckResultMessage(2, skipped.id(), spaceId, result);
        publishRaw(unknownVersion);
        publish(stored.id(), result);

        // when
        int consumed = consumer.consumeBatch();
        int drained = consumer.consumeBatch();

        // then
        assertThat(consumed).isEqualTo(1);
        assertThat(drained).isZero();
        long skippedResults = resultCount(skipped.id());
        long storedResults = resultCount(stored.id());
        assertThat(skippedResults).isZero();
        assertThat(storedResults).isEqualTo(1L);
    }

    @Test
    void everyErrorCategoryIsClassifiedOnce() {
        // given
        Set<ErrorCategory> successful = CheckStatePolicy.successfulCategories();

        // when
        for (ErrorCategory category : ErrorCategory.values()) {
            boolean expectedSuccessful = category == ErrorCategory.TARGET_DOWN;

            // then
            assertThat(successful.contains(category)).as(category.name()).isEqualTo(expectedSuccessful);
            assertThat(CheckStatePolicy.isSuccessful(category))
                    .as(category.name())
                    .isEqualTo(expectedSuccessful);
        }
        assertThat(CheckStatePolicy.isSuccessful(null)).isTrue();
    }

    private static String readPinnedMessage() throws IOException {
        Class<CheckResultConsumerIntegrationTest> type = CheckResultConsumerIntegrationTest.class;
        try (InputStream input = type.getResourceAsStream("/checks/check-result-message.json")) {
            InputStream source = Objects.requireNonNull(input);
            byte[] bytes = source.readAllBytes();
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    /**
     * Test classes share one database, so another class may leave results on the topic; each test here
     * counts only the messages it publishes itself. A batch is acknowledged even when it stores nothing.
     */
    private void drainResultsOfEarlierTests() {
        int stored = consumer.consumeBatch();
        while (stored > 0) {
            stored = consumer.consumeBatch();
        }
    }

    private void publishRaw(CheckResultMessage message) {
        TransactionTemplate template = new TransactionTemplate(bean(PlatformTransactionManager.class));
        ObjectMapper mapper = bean(ObjectMapper.class);
        MessageQueue queue = bean(MessageQueue.class);
        String payload = mapper.writeValueAsString(message);
        String key = CheckResultMessage.key(message.checkId());
        template.executeWithoutResult(status -> queue.publish(CheckResultMessage.TOPIC, key, payload));
    }

    @Test
    void aStateChangeClosesTheIntervalAndOpensANewOne() {
        // given
        Check check = createCheck("changed");
        Instant first = instant("2026-01-01T00:00:00Z");
        Instant second = instant("2026-01-01T00:00:10Z");

        // when
        publish(check.id(), result(CheckState.UP, null, first));
        consumer.consumeBatch();
        publish(check.id(), result(CheckState.DOWN, ErrorCategory.TARGET_DOWN, second));
        consumer.consumeBatch();

        // then
        List<IntervalRow> intervals = intervalRows(check.id());
        assertThat(intervals).hasSize(2);
        IntervalRow closed = intervals.get(0);
        IntervalRow open = intervals.get(1);
        assertThat(closed.state()).isEqualTo(CheckState.UP);
        assertThat(closed.startedAt()).isEqualTo(first);
        assertThat(closed.endedAt()).isEqualTo(second);
        assertThat(open.state()).isEqualTo(CheckState.DOWN);
        assertThat(open.startedAt()).isEqualTo(second);
        assertThat(open.endedAt()).isNull();
    }

    @Test
    void theSameStateKeepsTheOpenInterval() {
        // given
        Check check = createCheck("stable");
        UUID id = check.id();
        Instant first = instant("2026-01-01T00:00:00Z");
        Instant second = instant("2026-01-01T00:00:10Z");

        // when
        publish(id, result(CheckState.UP, null, first));
        consumer.consumeBatch();
        publish(id, result(CheckState.UP, null, second));
        consumer.consumeBatch();

        // then
        List<IntervalRow> intervals = intervalRows(id);
        assertThat(intervals).hasSize(1);
        IntervalRow open = intervals.getFirst();
        assertThat(open.state()).isEqualTo(CheckState.UP);
        assertThat(open.startedAt()).isEqualTo(first);
        assertThat(open.endedAt()).isNull();
        assertThat(resultCount(id)).isEqualTo(2L);
    }

    @Test
    void aLocationErrorIsNeverDown() {
        // given
        Check check = createCheck("location");
        UUID id = check.id();
        CheckResult locationError =
                result(CheckState.DOWN, ErrorCategory.LOCATION_NETWORK, instant("2026-01-01T00:00:00Z"));

        // when
        publish(id, locationError);
        consumer.consumeBatch();

        // then
        Check read = checks.get(spaceId, id);
        CheckResult latest = checks.latest(id).orElseThrow();
        CheckState evaluatedState =
                CheckStatePolicy.evaluate(locationError, true).state();
        assertThat(evaluatedState).isEqualTo(CheckState.UNKNOWN);
        assertThat(latest.state()).isEqualTo(CheckState.UNKNOWN);
        assertThat(read.state()).isEqualTo(CheckState.UNKNOWN);
    }

    @Test
    void aCheckWithoutASuccessfulResultNeedsAConfigurationReview() {
        // given
        CheckResult locationError =
                result(CheckState.UNKNOWN, ErrorCategory.LOCATION_NETWORK, instant("2026-01-01T00:00:00Z"));
        CheckResult successful = result(CheckState.UP, null, instant("2026-01-01T00:00:10Z"));

        // when
        CheckOutcome beforeFirstSuccess = CheckStatePolicy.evaluate(locationError, false);
        CheckOutcome afterFirstSuccess = CheckStatePolicy.evaluate(successful, true);

        // then
        assertThat(beforeFirstSuccess.state()).isEqualTo(CheckState.UNKNOWN);
        assertThat(beforeFirstSuccess.needsConfigurationReview()).isTrue();
        assertThat(afterFirstSuccess.state()).isEqualTo(CheckState.UP);
        assertThat(afterFirstSuccess.needsConfigurationReview()).isFalse();
    }

    @Test
    void onlyTheLeaderConsumesResults() {
        // given
        Check check = createCheck("leader");
        UUID id = check.id();
        Instant checkedAt = instant("2026-01-01T00:00:00Z");
        CheckResult result = result(CheckState.UP, null, checkedAt);
        publish(id, result);
        Clock clock = bean(Clock.class);
        Optional<LeaseGrant> noGrant = Optional.empty();
        LeaderLease followerLease = lease(noGrant);
        LeaderLease leaderLease = bean(LeaderLease.class);
        LeadershipProperties properties = bean(LeadershipProperties.class);
        TaskScheduler taskScheduler = bean(TaskScheduler.class);
        CheckResultConsumerLoop loop = new CheckResultConsumerLoop(consumer);
        LeaderLoopRunner follower =
                new LeaderLoopRunner(followerLease, properties, List.of(loop), taskScheduler, clock);
        LeaderLoopRunner leader = new LeaderLoopRunner(leaderLease, properties, List.of(loop), taskScheduler, clock);

        // when
        boolean followerConsumed = follower.runOnce(loop);
        Check afterFollower = checks.get(spaceId, id);
        boolean leaderConsumed = leader.runOnce(loop);
        Check afterLeader = checks.get(spaceId, id);

        // then
        assertThat(followerConsumed).isFalse();
        assertThat(afterFollower.state()).isEqualTo(CheckState.UNKNOWN);
        assertThat(leaderConsumed).isTrue();
        assertThat(afterLeader.state()).isEqualTo(CheckState.UP);
        assertThat(resultCount(id)).isEqualTo(1L);
    }

    private void publish(UUID checkId, CheckResult result) {
        TransactionTemplate template = new TransactionTemplate(bean(PlatformTransactionManager.class));
        template.executeWithoutResult(status -> results.publish(checkId, spaceId, result));
    }

    private long resultCount(UUID checkId) {
        return jdbc().sql("SELECT COUNT(*) FROM check_result WHERE check_id = :checkId")
                .param("checkId", checkId)
                .query(Long.class)
                .single();
    }

    private List<IntervalRow> intervalRows(UUID checkId) {
        return jdbc().sql("""
                        SELECT state, started_at, ended_at
                        FROM check_state_interval
                        WHERE check_id = :checkId
                        ORDER BY started_at, ended_at NULLS LAST
                        """)
                .param("checkId", checkId)
                .query((rs, rowNum) -> {
                    String state = rs.getString("state");
                    OffsetDateTime startedAt = rs.getObject("started_at", OffsetDateTime.class);
                    OffsetDateTime endedAt = rs.getObject("ended_at", OffsetDateTime.class);
                    CheckState parsedState = CheckState.valueOf(state);
                    return new IntervalRow(parsedState, startedAt.toInstant(), toInstant(endedAt));
                })
                .list();
    }

    private Check createCheck(String name) {
        CheckDraft draft = new CheckDraft(
                name, CheckType.HTTP, "https://" + name + ".test", 60, 10, 1, null, null, null, List.of());
        return checks.create(spaceId, draft, ACTOR);
    }

    private static @Nullable Instant toInstant(@Nullable OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    private static CheckResult result(CheckState state, @Nullable ErrorCategory category, Instant checkedAt) {
        return new CheckResult(null, checkedAt, state, category, null, null, null, null);
    }

    private static LeaderLease lease(Optional<LeaseGrant> grant) {
        return new LeaderLease() {
            @Override
            public Optional<LeaseGrant> acquireOrRenew(String name) {
                return grant;
            }

            @Override
            public void release(String name) {}

            @Override
            public boolean holds(String name, long token) {
                return grant.isPresent();
            }
        };
    }

    private static Instant instant(String value) {
        return Instant.parse(value);
    }

    private static String uniqueSlug(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private record IntervalRow(
            CheckState state, Instant startedAt, @Nullable Instant endedAt) {}
}
