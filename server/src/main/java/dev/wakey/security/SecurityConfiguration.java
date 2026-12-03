package dev.wakey.security;

import dev.wakey.ratelimit.RateLimitProperties;
import dev.wakey.ratelimit.RateLimiter;
import dev.wakey.security.apitoken.ApiTokenRateLimitFilter;
import dev.wakey.security.apitoken.ApiTokenSecurity;
import dev.wakey.security.auditlog.ForbiddenRequestLog;
import dev.wakey.security.auditlog.UnauthorizedRequestLog;
import dev.wakey.security.login.LoginFailureRedirect;
import dev.wakey.security.login.LoginRateLimitFilter;
import dev.wakey.security.rejection.RejectionResponder;
import dev.wakey.security.session.SessionMaxAgeFilter;
import dev.wakey.settings.SpaceSettings;
import dev.wakey.tokens.ApiTokens;
import dev.wakey.web.ApiPaths;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HeaderWriterLogoutHandler;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.ClearSiteDataHeaderWriter;
import org.springframework.security.web.header.writers.ClearSiteDataHeaderWriter.Directive;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/** The three filter chains, their logout endpoint and the security headers of every surface. */
@Configuration(proxyBeanMethods = false)
@RequiredArgsConstructor
class SecurityConfiguration {

    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; frame-ancestors 'none'";

    private static final String PERMISSIONS_POLICY = "camera=(), microphone=(), geolocation=()";

    private final UnauthorizedRequestLog unauthorized;

    private final ForbiddenRequestLog forbidden;

    private final ApiTokens apiTokens;

    private final RateLimiter rateLimiter;

    private final RateLimitProperties rateLimitProperties;

    private final SpaceSettings spaceSettings;

    private final RejectionResponder rejectionResponder;

    @Bean
    @Order(1)
    SecurityFilterChain statelessSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(ApiPaths.AGENT_V1_ALL, ApiPaths.PING_ALL, ApiPaths.PUBLIC_V1_ALL)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // This chain is STATELESS and never authenticates with a cookie, so CSRF has nothing to
                // protect; statelessSurfaceIgnoresTheSessionCookie proves the session cookie is ignored.
                .csrf(csrf -> csrf.disable())
                .requestCache(cache -> cache.disable())
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
                .headers(SecurityConfiguration::applyHeaders);
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain userSecurityFilterChain(
            HttpSecurity http,
            ObjectProvider<ClientRegistrationRepository> registrations,
            SecurityProperties properties,
            Clock clock)
            throws Exception {
        http.securityMatcher(ApiPaths.API_V1_ALL, ApiPaths.OAUTH2_ALL, ApiPaths.LOGIN_ALL, ApiPaths.LOGOUT)
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(ApiPaths.OAUTH2_ALL, ApiPaths.LOGIN_ALL)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, ApiPaths.API_V1_ALL)
                        .authenticated()
                        .requestMatchers(ApiPaths.API_V1_ALL)
                        .access(ApiTokenSecurity.writeAccess())
                        .anyRequest()
                        .authenticated())
                .csrf(csrf -> csrf.spa().ignoringRequestMatchers(ApiTokenSecurity.bearerApiRequests()))
                .requestCache(cache -> cache.disable())
                .exceptionHandling(exceptions -> exceptions
                        .defaultAuthenticationEntryPointFor(unauthorized, ApiTokenSecurity.apiRequests())
                        .accessDeniedHandler(forbidden))
                .logout(SecurityConfiguration::configureLogout)
                .headers(SecurityConfiguration::applyHeaders);
        SessionMaxAgeFilter maxAgeFilter = new SessionMaxAgeFilter(clock, properties.sessionMaxAge());
        http.addFilterBefore(maxAgeFilter, SecurityContextHolderFilter.class);
        LoginRateLimitFilter loginLimit =
                new LoginRateLimitFilter(rateLimiter, rateLimitProperties.login(), rejectionResponder);
        http.addFilterBefore(loginLimit, SecurityContextHolderFilter.class);
        var tokenFilter = ApiTokenSecurity.authenticationFilter(apiTokens, unauthorized);
        http.addFilterBefore(tokenFilter, CsrfFilter.class);
        ApiTokenRateLimitFilter tokenLimit =
                new ApiTokenRateLimitFilter(rateLimiter, spaceSettings, rejectionResponder);
        http.addFilterAfter(tokenLimit, CsrfFilter.class);
        if (registrations.getIfAvailable() != null) {
            configureLogin(http, properties.frontendUrl());
        }
        return http.build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(ApiPaths.HEALTHZ)
                        .permitAll()
                        .anyRequest()
                        .denyAll())
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
                .headers(SecurityConfiguration::applyHeaders);
        return http.build();
    }

    private static void configureLogin(HttpSecurity http, String frontendUrl) throws Exception {
        http.oauth2Login(oauth2 -> oauth2.loginPage(ApiPaths.OIDC_LOGIN_PAGE)
                .defaultSuccessUrl(frontendUrl, true)
                .failureHandler(new LoginFailureRedirect(frontendUrl)));
    }

    private static void configureLogout(LogoutConfigurer<HttpSecurity> logout) {
        logout.logoutRequestMatcher(PathPatternRequestMatcher.pathPattern(HttpMethod.POST, ApiPaths.LOGOUT))
                .addLogoutHandler(new HeaderWriterLogoutHandler(new ClearSiteDataHeaderWriter(Directive.COOKIES)))
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler());
    }

    private static void applyHeaders(HeadersConfigurer<HttpSecurity> headers) {
        headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY));
        headers.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER));
        headers.permissionsPolicyHeader(permissions -> permissions.policy(PERMISSIONS_POLICY));
    }
}
