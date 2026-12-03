package dev.wakey.checks.web;

import dev.wakey.web.ApiPaths;

/** The paths of the checks HTTP surface, shared by the operation annotations. */
public final class CheckPaths {

    public static final String COLLECTION = ApiPaths.SPACE + "/checks";

    public static final String COUNTS = COLLECTION + "/counts";

    public static final String ITEM = COLLECTION + "/{id}";

    public static final String PAUSE = ITEM + "/pause";

    public static final String RESUME = ITEM + "/resume";

    public static final String BULK = COLLECTION + "/bulk";

    private CheckPaths() {}
}
