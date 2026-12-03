package dev.wakey.security.apitoken;

import dev.wakey.security.auditlog.UnauthorizedRequestLog;
import dev.wakey.tokens.ApiTokens;
import dev.wakey.tokens.TokenScope;
import dev.wakey.web.ApiPaths;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/** The API token filter, its request matchers and the write-scope rule of the user chain. */
public final class ApiTokenSecurity {

    private static final RequestMatcher API_REQUESTS = PathPatternRequestMatcher.pathPattern(ApiPaths.API_V1_ALL);

    private static final RequestMatcher BEARER_API_REQUESTS =
            request -> API_REQUESTS.matches(request) && BearerApiTokenConverter.hasBearerSecret(request);

    private static final String SCOPE_READ = ApiTokenAuthentication.scopeAuthority(TokenScope.READ);

    private static final AuthorizationManager<RequestAuthorizationContext> READ_SCOPE_ONLY = AuthorizationManagers.not(
            AuthorityAuthorizationManager.<RequestAuthorizationContext>hasAuthority(SCOPE_READ));

    /** An authenticated session user or write token may write; a read token has the read authority. */
    private static final AuthorizationManager<RequestAuthorizationContext> API_WRITE_ACCESS =
            AuthorizationManagers.allOf(AuthenticatedAuthorizationManager.authenticated(), READ_SCOPE_ONLY);

    private ApiTokenSecurity() {}

    public static RequestMatcher apiRequests() {
        return API_REQUESTS;
    }

    public static RequestMatcher bearerApiRequests() {
        return BEARER_API_REQUESTS;
    }

    public static AuthorizationManager<RequestAuthorizationContext> writeAccess() {
        return API_WRITE_ACCESS;
    }

    public static AuthenticationFilter authenticationFilter(ApiTokens tokens, UnauthorizedRequestLog unauthorized) {
        AuthenticationProvider provider = new ApiTokenAuthenticationProvider(tokens);
        AuthenticationManager manager = new ProviderManager(provider);
        AuthenticationFilter filter = new AuthenticationFilter(manager, new BearerApiTokenConverter());
        filter.setRequestMatcher(API_REQUESTS);
        filter.setFailureHandler(
                (request, response, unusedException) -> unauthorized.rejectInvalidToken(request, response));
        // The four-argument default calls this handler and then continues the chain; the default
        // SavedRequestAware handler would redirect instead.
        filter.setSuccessHandler((unusedRequest, unusedResponse, unusedAuthentication) -> {});
        return filter;
    }
}
