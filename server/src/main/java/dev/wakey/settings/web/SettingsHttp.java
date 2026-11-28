package dev.wakey.settings.web;

import dev.wakey.web.ApiPaths;

/** The paths of the settings HTTP surface. */
final class SettingsHttp {

    static final String COLLECTION = ApiPaths.API_V1 + "/spaces/{slug}/settings";

    static final String ITEM = COLLECTION + "/{key}";

    static final String PLAN = ApiPaths.API_V1 + "/spaces/{slug}/plan";

    private SettingsHttp() {}
}
