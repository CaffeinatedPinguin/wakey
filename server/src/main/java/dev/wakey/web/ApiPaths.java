package dev.wakey.web;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;

/** The HTTP surface prefixes and security endpoints; each module owns the paths below them. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ApiPaths {

    private static final String ALL = "/**";

    public static final String API_V1 = "/api/v1";

    public static final String API_V1_ALL = API_V1 + ALL;

    public static final String SLUG_VARIABLE = "slug";

    public static final String SLUG_PATH = "{" + SLUG_VARIABLE + "}";

    public static final String SPACES = API_V1 + "/spaces";

    public static final String SPACE = SPACES + "/" + SLUG_PATH;

    public static final String AGENT_V1 = "/agent/v1";

    public static final String AGENT_V1_ALL = AGENT_V1 + ALL;

    public static final String PING = "/ping";

    public static final String PING_ALL = PING + ALL;

    public static final String PUBLIC_V1 = "/public/v1";

    public static final String PUBLIC_V1_ALL = PUBLIC_V1 + ALL;

    public static final String OAUTH2 = "/oauth2";

    public static final String OAUTH2_ALL = OAUTH2 + ALL;

    public static final String LOGIN = "/login";

    public static final String LOGIN_ALL = LOGIN + ALL;

    public static final String OIDC_AUTHORIZATION =
            OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI;

    public static final String OIDC_AUTHORIZATION_ALL = OIDC_AUTHORIZATION + ALL;

    public static final String OIDC_CALLBACK = OAuth2LoginAuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI;

    public static final String OIDC_LOGIN_PAGE = OIDC_AUTHORIZATION + "/oidc";

    public static final String LOGOUT = "/logout";

    public static final String HEALTHZ = "/healthz";
}
