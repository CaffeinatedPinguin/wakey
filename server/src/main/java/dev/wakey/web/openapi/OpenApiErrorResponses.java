package dev.wakey.web.openapi;

import dev.wakey.web.ApiPaths;
import dev.wakey.web.error.CommonError;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

/**
 * Documents every error answer of the public contract as one RFC 9457 body: the shared {@code
 * 401}, the {@code 404} of every operation that reads a {@code {slug}}, the token {@code 429} with
 * its {@code Retry-After}, and every other {@code 4xx}/{@code 5xx} answer declared by an operation
 * annotation. The {@code 429} is skipped for an operation whose only security requirement is the
 * browser session, because an API token can never reach such an operation.
 */
public final class OpenApiErrorResponses implements GlobalOperationCustomizer {

    private static final String UNAUTHORIZED = statusCode(CommonError.UNAUTHENTICATED);

    private static final String NOT_FOUND = statusCode(CommonError.NOT_FOUND);

    private static final String TOO_MANY_REQUESTS = statusCode(CommonError.TOO_MANY_REQUESTS);

    private static final String RETRY_AFTER_DESCRIPTION = "Seconds to wait before retrying.";

    private static final Set<String> SESSION_SECURITY = Set.of(OpenApiSecurityConfiguration.SESSION_AUTH);

    private static final int STATUS_CODE_LENGTH = 3;

    private final String errorSchemaRef;

    public OpenApiErrorResponses(String errorSchemaRef) {
        this.errorSchemaRef = errorSchemaRef;
    }

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        ApiResponses responses = ensureResponses(operation);
        addMissingError(responses, UNAUTHORIZED, CommonError.UNAUTHENTICATED.getDetail());
        if (readsSlug(handlerMethod)) {
            addMissingError(responses, NOT_FOUND, CommonError.NOT_FOUND.getDetail());
        }
        if (!isSessionOnly(operation)) {
            ensureTooManyRequests(responses);
        }
        for (Map.Entry<String, ApiResponse> response : responses.entrySet()) {
            documentError(response.getKey(), response.getValue());
        }
        return operation;
    }

    private static ApiResponses ensureResponses(Operation operation) {
        ApiResponses responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }
        return responses;
    }

    private void addMissingError(ApiResponses responses, String code, String description) {
        if (!responses.containsKey(code)) {
            responses.addApiResponse(code, errorResponse(description));
        }
    }

    private void ensureTooManyRequests(ApiResponses responses) {
        ApiResponse response = responses.get(TOO_MANY_REQUESTS);
        if (response == null) {
            response = errorResponse(CommonError.TOO_MANY_REQUESTS.getDetail());
            responses.addApiResponse(TOO_MANY_REQUESTS, response);
        }
        response.addHeaderObject(HttpHeaders.RETRY_AFTER, retryAfterHeader());
    }

    private static Header retryAfterHeader() {
        return new Header().description(RETRY_AFTER_DESCRIPTION).schema(new StringSchema());
    }

    private void documentError(String code, ApiResponse response) {
        if (isError(code)) {
            response.setContent(errorContent());
        }
    }

    private static boolean isError(String code) {
        if (!isStatusCode(code)) {
            return false;
        }
        HttpStatusCode status = HttpStatusCode.valueOf(Integer.parseInt(code));
        return status.isError();
    }

    private static boolean isStatusCode(String code) {
        return code.length() == STATUS_CODE_LENGTH && code.chars().allMatch(Character::isDigit);
    }

    private static String statusCode(CommonError error) {
        HttpStatusCode status = error.getStatus();
        return String.valueOf(status.value());
    }

    private ApiResponse errorResponse(String description) {
        return new ApiResponse().description(description).content(errorContent());
    }

    private Content errorContent() {
        Schema<?> schema = new Schema<>().$ref(errorSchemaRef);
        MediaType mediaType = new MediaType().schema(schema);
        Content content = new Content();
        content.addMediaType(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE, mediaType);
        return content;
    }

    private static boolean isSessionOnly(Operation operation) {
        List<SecurityRequirement> security = operation.getSecurity();
        if (security == null || security.isEmpty()) {
            return false;
        }
        boolean sessionOnly = true;
        for (SecurityRequirement requirement : security) {
            sessionOnly = sessionOnly && requirement.keySet().equals(SESSION_SECURITY);
        }
        return sessionOnly;
    }

    private static boolean readsSlug(HandlerMethod handlerMethod) {
        Class<?> beanType = handlerMethod.getBeanType();
        RequestMapping classMapping = AnnotatedElementUtils.findMergedAnnotation(beanType, RequestMapping.class);
        RequestMapping methodMapping =
                AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), RequestMapping.class);
        return containsSlug(classMapping) || containsSlug(methodMapping);
    }

    private static boolean containsSlug(@Nullable RequestMapping mapping) {
        return mapping != null && containsSlugPath(mapping.path());
    }

    private static boolean containsSlugPath(String[] paths) {
        for (String path : paths) {
            if (path.contains(ApiPaths.SLUG_PATH)) {
                return true;
            }
        }
        return false;
    }
}
