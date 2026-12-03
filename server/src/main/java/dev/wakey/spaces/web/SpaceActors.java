package dev.wakey.spaces.web;

import dev.wakey.spaces.SpaceService;
import dev.wakey.spaces.access.AdminOnly;
import dev.wakey.spaces.access.SpaceCaller;
import dev.wakey.spaces.access.SpaceReader;
import dev.wakey.spaces.access.SpaceWriter;
import dev.wakey.web.ApiPaths;
import dev.wakey.web.actor.CurrentUser;
import dev.wakey.web.actor.TokenSpaces;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import java.security.Principal;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Resolves the space actor arguments of the HTTP adapters from the request authentication. It
 * applies the token scope, the space visibility and the write or Admin rule before a request body
 * is read.
 */
@Slf4j
@Component
@RequiredArgsConstructor
final class SpaceActors implements HandlerMethodArgumentResolver {

    private static final Set<Class<?>> SUPPORTED =
            Set.of(SpaceReader.class, SpaceWriter.class, SpaceUpsert.class, SpaceCaller.class);

    private final SpaceService spaces;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return SUPPORTED.contains(parameter.getParameterType());
    }

    @Override
    public @Nullable Object resolveArgument(
            MethodParameter parameter,
            @Nullable ModelAndViewContainer mavContainer,
            NativeWebRequest request,
            @Nullable WebDataBinderFactory binderFactory) {
        Class<?> type = parameter.getParameterType();
        Object argument;
        if (type == SpaceReader.class) {
            argument = spaceReader(request);
        } else if (type == SpaceWriter.class) {
            argument = spaceWriter(request, parameter.hasMethodAnnotation(AdminOnly.class));
        } else if (type == SpaceUpsert.class) {
            argument = spaceUpsert(request);
        } else {
            argument = spaceCaller(request);
        }
        return argument;
    }

    private Object spaceReader(NativeWebRequest request) {
        String slug = slug(request);
        CurrentUser user = spaceUser(request, slug);
        return new SpaceReader(user, spaces.view(user, slug));
    }

    private Object spaceWriter(NativeWebRequest request, boolean adminOnly) {
        String slug = slug(request);
        CurrentUser user = spaceUser(request, slug);
        var view = adminOnly ? spaces.viewForAdmin(user, slug) : spaces.viewForWrite(user, slug);
        boolean token = TokenSpaces.of(authentication(request)).isPresent();
        return SpaceWriter.of(user, view, token);
    }

    private Object spaceUpsert(NativeWebRequest request) {
        String slug = slug(request);
        CurrentUser user = spaceUser(request, slug);
        if (spaces.exists(slug)) {
            spaces.viewForWrite(user, slug);
        }
        return new SpaceUpsert(user);
    }

    private CurrentUser spaceUser(NativeWebRequest request, String slug) {
        Authentication authentication = authentication(request);
        TokenSpaces.requireSpace(authentication, slug);
        return CurrentUser.from(authentication);
    }

    private static Object spaceCaller(NativeWebRequest request) {
        Authentication authentication = authentication(request);
        String slug = TokenSpaces.of(authentication).orElse("");
        return new SpaceCaller(CurrentUser.from(authentication), slug);
    }

    private static Authentication authentication(NativeWebRequest request) {
        Principal principal = request.getUserPrincipal();
        if (principal instanceof Authentication) {
            return (Authentication) principal;
        }
        throw new ApiException(CommonError.UNAUTHENTICATED);
    }

    private static String slug(NativeWebRequest request) {
        Object variables =
                request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        String slug = "";
        if (variables instanceof Map<?, ?> map) {
            Object value = map.get(ApiPaths.SLUG_VARIABLE);
            if (value instanceof String found) {
                slug = found;
            }
        }
        return slug;
    }
}
