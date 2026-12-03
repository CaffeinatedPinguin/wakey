package dev.wakey.testsupport;

import dev.wakey.audit.AuditActor;
import dev.wakey.web.actor.CurrentUser;

/** Builds the audit actor of a test caller for the domain calls that accept one. */
public final class AuditActors {

    private AuditActors() {}

    public static AuditActor user(CurrentUser user) {
        return AuditActor.of(user.subject(), false);
    }
}
