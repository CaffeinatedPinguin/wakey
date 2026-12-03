package dev.wakey.security.auditlog;

import dev.wakey.security.rejection.RejectReason;
import dev.wakey.tokens.TokenError;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Logs every 401 and audits only a rejected token, then renders it through the single MVC exception advice. */
@Slf4j
@Component
public final class UnauthorizedRequestLog implements AuthenticationEntryPoint {

    private static final int UNAUTHENTICATED_STATUS =
            CommonError.UNAUTHENTICATED.getStatus().value();

    private static final String INVALID_TOKEN_CHALLENGE = "Bearer error=\"invalid_token\"";

    private final HandlerExceptionResolver resolver;

    private final RequestAudit requestAudit;

    public UnauthorizedRequestLog(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver, RequestAudit requestAudit) {
        this.resolver = resolver;
        this.requestAudit = requestAudit;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) {
        logRejected(RejectReason.MISSING_AUTHENTICATION.getWireName(), request);
        if (response.isCommitted()) {
            return;
        }
        if (resolver.resolveException(request, response, null, exception) == null) {
            response.setStatus(UNAUTHENTICATED_STATUS);
        }
    }

    /** Rejects a presented token with the RFC 6750 challenge and a fixed reason. */
    public void rejectInvalidToken(HttpServletRequest request, HttpServletResponse response) {
        String reason = RejectReason.INVALID_TOKEN.getWireName();
        logRejected(reason, request);
        requestAudit.deniedAsSystem(reason);
        if (response.isCommitted()) {
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, INVALID_TOKEN_CHALLENGE);
        ApiException exception = new ApiException(TokenError.INVALID_TOKEN);
        if (resolver.resolveException(request, response, null, exception) == null) {
            response.setStatus(UNAUTHENTICATED_STATUS);
        }
    }

    private void logRejected(String reason, HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        log.info("request rejected: reason={} method={} path={}", reason, method, path);
    }
}
