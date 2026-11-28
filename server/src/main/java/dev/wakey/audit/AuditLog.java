package dev.wakey.audit;

import dev.wakey.audit.internal.AuditEventEntity;
import dev.wakey.audit.internal.AuditStore;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Append-only audit log; it is also the change history of a single object. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLog {

    /** The longest accepted serialized {@code details} payload, in characters. */
    public static final int MAX_DETAILS_LENGTH = 4000;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final AuditStore store;

    private final Clock clock;

    /**
     * Appends one successful API write as part of the caller's transaction.
     *
     * @param change the write to append
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditChange change) {
        append(change, AuditOutcome.SUCCESS, AuditSource.API);
    }

    /**
     * Appends one security event in its own transaction. Use it for events that are not part of a
     * business write, such as a login or a rejected request.
     *
     * @param change the event to append
     * @param outcome whether the event succeeded or was denied
     * @param source where the event came from
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSecurityEvent(AuditChange change, AuditOutcome outcome, AuditSource source) {
        append(change, outcome, source);
    }

    private void append(AuditChange change, AuditOutcome outcome, AuditSource source) {
        String details = JSON.writeValueAsString(change.details());
        if (details.length() > MAX_DETAILS_LENGTH) {
            throw new IllegalArgumentException(
                    "details must be at most " + MAX_DETAILS_LENGTH + " characters, but was " + details.length());
        }
        AuditActor actor = change.actor();
        AuditEventEntity event = new AuditEventEntity(
                UUID.randomUUID(),
                clock.instant(),
                actor.subject(),
                actor.kind(),
                source,
                change.spaceId(),
                change.action(),
                change.objectType(),
                change.objectId(),
                outcome,
                details);
        store.append(event);
        log.debug("Recorded audit event {} for {} {}", change.action(), change.objectType(), change.objectId());
    }

    /**
     * Returns the history of one object in one space, newest first. A null space reads only the
     * entries that belong to no space, so one space never sees another space's history.
     *
     * @param spaceId the space that owns the object, or null for entries without a space
     * @param objectType the object kind, for example {@code space}
     * @param objectId the object identifier
     * @param page the cursor to resume after and the maximum number of entries
     * @return the next entries of the object, newest first
     */
    public List<AuditRecord> history(@Nullable UUID spaceId, String objectType, String objectId, AuditPage page) {
        List<AuditRecord> records = store.history(spaceId, objectType, objectId, page);
        log.debug("Read {} audit events for {} {}", records.size(), objectType, objectId);
        return records;
    }
}
