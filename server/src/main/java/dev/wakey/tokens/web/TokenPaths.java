package dev.wakey.tokens.web;

import dev.wakey.web.ApiPaths;

/** The paths of the token HTTP surface, shared by the operation annotations. */
final class TokenPaths {

    static final String COLLECTION = ApiPaths.SPACE + "/tokens";

    static final String ITEM = COLLECTION + "/{id}";

    private TokenPaths() {}
}
