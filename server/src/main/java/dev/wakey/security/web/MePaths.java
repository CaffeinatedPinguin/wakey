package dev.wakey.security.web;

import dev.wakey.web.ApiPaths;

/** The paths of the caller's own profile surface, shared by both controllers. */
final class MePaths {

    static final String ME = ApiPaths.API_V1 + "/me";

    static final String SESSIONS = ME + "/sessions";

    static final String SESSION = SESSIONS + "/{id}";

    private MePaths() {}
}
