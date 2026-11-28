package dev.wakey.security;

import dev.wakey.tokens.TokenError;
import dev.wakey.web.ApiException;
import dev.wakey.web.CommonError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/** Logs every 401 with a fixed reason and renders it through the single MVC exception advice. */
@Slf4j
@Component
@RequiredArgsConstructor
final class UnauthorizedRequestLog implements AuthenticationEntryPoint {

    private static final String INVALID_TOKEN = "invalid-token";

    private static final String INVALID_TOKEN_CHALLENGE = "Bearer error=\"invalid_token\"";

    private final RejectionResponder responder;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) {
        logRejected(RejectReason.MISSING_AUTHENTICATION.getWireName(), request);
        responder.render(request, response, new ApiException(CommonError.UNAUTHENTICATED));
    }

    /** Rejects a presented token with the RFC 6750 challenge and a fixed reason. */
    void rejectInvalidToken(HttpServletRequest request, HttpServletResponse response) {
        logRejected(INVALID_TOKEN, request);
        responder.renderChallenge(
                request, response, new ApiException(TokenError.INVALID_TOKEN), INVALID_TOKEN_CHALLENGE);
    }

    private static void logRejected(String reason, HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        log.info("request rejected: reason={} method={} path={}", reason, method, path);
    }
}
