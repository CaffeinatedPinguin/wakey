package dev.wakey.security.rejection;

import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Renders a rejection through the single MVC error advice, with an optional protocol header. */
@Component
public final class RejectionResponder {

    private final HandlerExceptionResolver resolver;

    RejectionResponder(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    void render(HttpServletRequest request, HttpServletResponse response, ApiException error) {
        if (response.isCommitted()) {
            return;
        }
        if (resolver.resolveException(request, response, null, error) == null) {
            int status = error.getErrorCode().getStatus().value();
            response.setStatus(status);
        }
    }

    /** Rejects with the RFC 6750 challenge of a token endpoint. */
    void renderChallenge(
            HttpServletRequest request, HttpServletResponse response, ApiException error, String challenge) {
        if (response.isCommitted()) {
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        render(request, response, error);
    }

    /** Renders a denied acquire as the shared problem body with a whole-second Retry-After. */
    public void renderTooManyRequests(HttpServletRequest request, HttpServletResponse response, Duration retryAfter) {
        if (response.isCommitted()) {
            return;
        }
        long secondsPerUnit = Duration.ofSeconds(1).toMillis();
        long millis = retryAfter.toMillis();
        long roundedUp = Math.ceilDiv(millis, secondsPerUnit);
        long seconds = Math.max(1L, roundedUp);
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
        render(request, response, new ApiException(CommonError.TOO_MANY_REQUESTS));
    }
}
