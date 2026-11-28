package dev.wakey.checks;

import dev.wakey.checks.domain.CheckStatePolicy;
import dev.wakey.checks.internal.CheckResultStore;
import dev.wakey.messaging.MessageQueue;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** The append-only results of checks and the queue they travel through. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckResults {

    private final CheckResultStore store;

    private final MessageQueue queue;

    private final ObjectMapper objectMapper;

    /**
     * Publishes one result as part of the caller's transaction. A caller that does not name a
     * location gets the server location.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(UUID checkId, UUID spaceId, CheckResult result) {
        CheckResult located = result.locationId() == null ? result.withLocation(CheckResult.SERVER_LOCATION) : result;
        CheckResultMessage message = new CheckResultMessage(CheckResultMessage.VERSION, checkId, spaceId, located);
        queue.publish(
                CheckResultMessage.TOPIC, CheckResultMessage.key(checkId), objectMapper.writeValueAsString(message));
    }

    /**
     * Stores a message consumed from the queue. A repeated message fails the deterministic primary
     * key and is skipped by the caller, so at-least-once delivery never creates a second result.
     */
    @Transactional(propagation = Propagation.NESTED)
    public boolean recordFromMessage(CheckResultMessage message) {
        UUID checkId = message.checkId();
        CheckResult result = message.result();
        boolean hasSuccessfulResult = store.hasSuccessfulResult(checkId);
        CheckOutcome outcome = CheckStatePolicy.evaluate(result, hasSuccessfulResult);
        if (outcome.needsConfigurationReview()) {
            log.debug("Check {} needs a configuration review", checkId);
        }
        CheckResult effective = result.withState(outcome.state());
        boolean stored = store.record(checkId, effective, outcome.needsConfigurationReview());
        if (!stored) {
            log.debug("Skipping a result of a missing check {}", checkId);
        }
        return stored;
    }

    /** Tells whether the check has no successful result yet and needs a configuration review. */
    public boolean needsConfigurationReview(UUID checkId) {
        return store.needsConfigurationReview(List.of(checkId)).contains(checkId);
    }

    /** The checks among the given ids that have no successful result yet. */
    public Set<UUID> checksNeedingConfigurationReview(Collection<UUID> checkIds) {
        return store.needsConfigurationReview(checkIds);
    }

    /** The newest result of the check, if any. */
    public Optional<CheckResult> latest(UUID checkId) {
        return store.latest(checkId);
    }

    /** The newest results of the check, newest first. */
    public List<CheckResult> recent(UUID checkId, int limit) {
        return store.recent(checkId, limit);
    }
}
