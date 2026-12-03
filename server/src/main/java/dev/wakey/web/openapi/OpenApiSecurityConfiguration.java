package dev.wakey.web.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documents the two ways into the public API: a bearer token and the browser session cookie. */
@Configuration(proxyBeanMethods = false)
public class OpenApiSecurityConfiguration {

    private static final String BEARER_AUTH = "bearerAuth";

    public static final String SESSION_AUTH = "sessionAuth";

    private static final String BEARER_FORMAT = "wakey API token";

    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    @Bean
    GlobalOpenApiCustomizer securitySchemes(ServerProperties serverProperties) {
        return openApi -> documentSchemes(openApi, sessionCookieName(serverProperties));
    }

    private static void documentSchemes(OpenAPI openApi, String sessionCookie) {
        Components components = Objects.requireNonNullElseGet(openApi.getComponents(), Components::new);
        components.addSecuritySchemes(BEARER_AUTH, bearerScheme());
        components.addSecuritySchemes(SESSION_AUTH, sessionScheme(sessionCookie));
        openApi.setComponents(components);
        openApi.addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
        openApi.addSecurityItem(new SecurityRequirement().addList(SESSION_AUTH));
    }

    private static SecurityScheme bearerScheme() {
        SecurityScheme scheme = new SecurityScheme();
        scheme.setType(SecurityScheme.Type.HTTP);
        scheme.setScheme("bearer");
        scheme.setBearerFormat(BEARER_FORMAT);
        scheme.setDescription("An API token issued for one space, sent as Authorization: Bearer wk_...");
        return scheme;
    }

    private static SecurityScheme sessionScheme(String cookieName) {
        SecurityScheme scheme = new SecurityScheme();
        scheme.setType(SecurityScheme.Type.APIKEY);
        scheme.setIn(SecurityScheme.In.COOKIE);
        scheme.setName(cookieName);
        String description =
                "The browser session cookie; state-changing requests also send the " + CSRF_HEADER + " CSRF header";
        scheme.setDescription(description);
        return scheme;
    }

    private static String sessionCookieName(ServerProperties serverProperties) {
        @Nullable
        String cookieName =
                serverProperties.getServlet().getSession().getCookie().getName();
        return Objects.requireNonNull(cookieName, "server.servlet.session.cookie.name");
    }
}
