package dev.wakey.checks.execution;

import java.util.UUID;

/** One check result travelling through the queue; its key keeps results of one check ordered. */
public record CheckResultMessage(int version, UUID checkId, UUID spaceId, CheckResult result) {

    /** The queue topic of check results. */
    public static final String TOPIC = "check.result";

    /** The message format this consumer understands. */
    public static final int VERSION = 1;

    /** The queue key of the message: the check id, so results of one check stay ordered. */
    public static String key(UUID checkId) {
        return checkId.toString();
    }
}
