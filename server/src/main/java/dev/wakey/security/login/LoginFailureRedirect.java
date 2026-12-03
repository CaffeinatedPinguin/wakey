package dev.wakey.security.login;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** Sends a failed login back to the frontend with one fixed marker and no error details. */
public final class LoginFailureRedirect implements AuthenticationFailureHandler {

    private static final String LOGIN_PARAMETER = "login";

    private static final String LOGIN_FAILED = "failed";

    private final String redirectUrl;

    public LoginFailureRedirect(String frontendUrl) {
        this.redirectUrl = failureUrl(frontendUrl);
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        invalidateSession(request);
        response.sendRedirect(redirectUrl);
    }

    private static String failureUrl(String frontendUrl) {
        return UriComponentsBuilder.fromUriString(frontendUrl)
                .queryParam(LOGIN_PARAMETER, LOGIN_FAILED)
                .toUriString();
    }

    private static void invalidateSession(HttpServletRequest request) {
        @Nullable HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
