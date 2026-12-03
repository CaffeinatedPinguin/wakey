package dev.wakey.security.auditlog;

import dev.wakey.security.apitoken.ApiTokenAuthentication;
import dev.wakey.security.rejection.RejectReason;
import dev.wakey.tokens.TokenScope;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.ApiRequestDenied;
import dev.wakey.web.error.CommonError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Logs and audits every 403 with a fixed reason and renders it through the single MVC exception advice. */
@Slf4j
@Component
public final class ForbiddenRequestLog implements AccessDeniedHandler {

    private static final int FORBIDDEN_STATUS =
            CommonError.FORBIDDEN.getStatus().value();

    private static final String INSUFFICIENT_SCOPE_CHALLENGE = "Bearer error=\"insufficient_scope\"";

    private static final String SCOPE_READ = ApiTokenAuthentication.scopeAuthority(TokenScope.READ);

    private final HandlerExceptionResolver resolver;

    private final RequestAudit requestAudit;

    public ForbiddenRequestLog(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver, RequestAudit requestAudit) {
        this.resolver = resolver;
        this.requestAudit = requestAudit;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception) {
        if (isInsufficientScope()) {
            rejectInsufficientScope(request, response);
        } else {
            String reason = reasonFor(exception).getWireName();
            logRejected(reason, request);
            requestAudit.denied(reason);
            render(request, response, exception);
        }
    }

    /** Rejects a token whose scope is too small, with the RFC 6750 challenge and a fixed reason. */
    void rejectInsufficientScope(HttpServletRequest request, HttpServletResponse response) {
        logRejected(RejectReason.INSUFFICIENT_SCOPE.getWireName(), request);
        if (response.isCommitted()) {
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, INSUFFICIENT_SCOPE_CHALLENGE);
        render(request, response, new ApiException(CommonError.INSUFFICIENT_SCOPE));
    }

    /** Audits a domain 403 that the MVC advice reports instead of the security filter chain. */
    @EventListener
    void onApiRequestDenied(ApiRequestDenied denied) {
        requestAudit.denied(denied.reason());
    }

    private void render(HttpServletRequest request, HttpServletResponse response, RuntimeException exception) {
        if (response.isCommitted()) {
            return;
        }
        if (resolver.resolveException(request, response, null, exception) == null) {
            response.setStatus(FORBIDDEN_STATUS);
        }
    }

    private static boolean isInsufficientScope() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(SCOPE_READ::equals);
    }

    private void logRejected(String reason, HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        log.warn("request rejected: reason={} method={} path={}", reason, method, path);
    }

    private static RejectReason reasonFor(AccessDeniedException exception) {
        RejectReason reason = RejectReason.ACCESS_DENIED;
        if (exception instanceof MissingCsrfTokenException) {
            reason = RejectReason.CSRF_TOKEN_MISSING;
        } else if (exception instanceof InvalidCsrfTokenException) {
            reason = RejectReason.CSRF_TOKEN_INVALID;
        }
        return reason;
    }
}
