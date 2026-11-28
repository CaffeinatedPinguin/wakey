package dev.wakey.checks.web;

import dev.wakey.web.ApiPaths;

/** The paths of the checks HTTP surface, shared by the operation annotations. */
final class CheckPaths {

    static final String COLLECTION = ApiPaths.SPACE + "/checks";

    static final String COUNTS = COLLECTION + "/counts";

    static final String ITEM = COLLECTION + "/{id}";

    static final String PAUSE = ITEM + "/pause";

    static final String RESUME = ITEM + "/resume";

    static final String BULK = COLLECTION + "/bulk";

    private CheckPaths() {}
}
