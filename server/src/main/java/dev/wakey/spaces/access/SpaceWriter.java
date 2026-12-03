package dev.wakey.spaces.access;

import dev.wakey.audit.AuditActor;
import dev.wakey.spaces.SpaceView;
import dev.wakey.web.actor.CurrentUser;

/**
 * The caller and the space read for a write; a viewer is refused before the body is validated. The
 * actor carries the subject and the token provenance of the write.
 */
public record SpaceWriter(CurrentUser user, SpaceView space, AuditActor actor) {

    public static SpaceWriter of(CurrentUser user, SpaceView space, boolean token) {
        String subject = user.subject();
        AuditActor actor = AuditActor.of(subject, token);
        return new SpaceWriter(user, space, actor);
    }
}
