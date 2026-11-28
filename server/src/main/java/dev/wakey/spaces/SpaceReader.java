package dev.wakey.spaces;

import dev.wakey.web.CurrentUser;

/** The caller and the space read from the {@code {slug}} path variable. */
public record SpaceReader(CurrentUser user, SpaceView space) {}
