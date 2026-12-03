package dev.wakey.web.actor;

import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import java.security.Principal;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Resolves the authenticated caller arguments shared by every HTTP adapter. It rejects a session-only
 * argument for an API token before the request body is read.
 */
@Slf4j
@Component
final class WebActors implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        Class<?> type = parameter.getParameterType();
        return type == CurrentUser.class || type == SessionUser.class;
    }

    @Override
    public @Nullable Object resolveArgument(
            MethodParameter parameter,
            @Nullable ModelAndViewContainer mavContainer,
            NativeWebRequest request,
            @Nullable WebDataBinderFactory binderFactory) {
        Authentication authentication = authentication(request);
        if (parameter.getParameterType() == CurrentUser.class) {
            return CurrentUser.from(authentication);
        }
        return sessionUser(authentication);
    }

    private static SessionUser sessionUser(Authentication authentication) {
        if (TokenSpaces.of(authentication).isPresent()) {
            log.debug("Rejected a session-only argument for an API token request");
            throw new ApiException(CommonError.INSUFFICIENT_SCOPE);
        }
        return new SessionUser(CurrentUser.from(authentication));
    }

    private static Authentication authentication(NativeWebRequest request) {
        Principal principal = request.getUserPrincipal();
        if (principal instanceof Authentication authentication) {
            return authentication;
        }
        throw new ApiException(CommonError.UNAUTHENTICATED);
    }
}
