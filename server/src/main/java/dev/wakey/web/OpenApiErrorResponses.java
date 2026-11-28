package dev.wakey.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

/**
 * Documents the answers every public API operation shares: the 401, the slug 404 and the token 429.
 * The 429 is skipped for an operation whose only security requirement is the browser session,
 * because an API token can never reach such an operation.
 */
final class OpenApiErrorResponses {

    private static final String SESSION_SCHEME = "sessionAuth";

    private static final Set<String> SESSION_SECURITY = Set.of(SESSION_SCHEME);

    private static final String SLUG = "{slug}";

    private final String errorSchemaRef;

    private OpenApiErrorResponses(String errorSchemaRef) {
        this.errorSchemaRef = errorSchemaRef;
    }

    static OperationCustomizer unauthenticated(String errorSchemaRef) {
        return new OpenApiErrorResponses(errorSchemaRef)::documentUnauthenticated;
    }

    static OperationCustomizer slugNotFound(String errorSchemaRef) {
        return new OpenApiErrorResponses(errorSchemaRef)::documentSlugNotFound;
    }

    static OpenApiCustomizer tooManyRequests(String errorSchemaRef) {
        return new OpenApiErrorResponses(errorSchemaRef)::documentTooManyRequests;
    }

    private Operation documentUnauthenticated(Operation operation, HandlerMethod handlerMethod) {
        add(operation, CommonError.UNAUTHENTICATED);
        return operation;
    }

    private Operation documentSlugNotFound(Operation operation, HandlerMethod handlerMethod) {
        if (readsSlug(handlerMethod)) {
            add(operation, CommonError.NOT_FOUND);
        }
        return operation;
    }

    private void documentTooManyRequests(OpenAPI openApi) {
        Paths paths = openApi.getPaths();
        if (paths == null) {
            return;
        }
        for (PathItem pathItem : paths.values()) {
            documentTooManyRequests(pathItem.readOperations());
        }
    }

    private void documentTooManyRequests(List<Operation> operations) {
        for (Operation operation : operations) {
            if (!isSessionOnly(operation)) {
                addTooManyRequests(operation);
            }
        }
    }

    private void addTooManyRequests(Operation operation) {
        ErrorCode error = CommonError.TOO_MANY_REQUESTS;
        ApiResponse response = responseOf(error);
        response.addHeaderObject(HttpHeaders.RETRY_AFTER, retryAfterHeader());
        responsesOf(operation).addApiResponse(statusOf(error), response);
    }

    private void add(Operation operation, ErrorCode error) {
        responsesOf(operation).addApiResponse(statusOf(error), responseOf(error));
    }

    private ApiResponse responseOf(ErrorCode error) {
        return OpenApiErrorResponse.of(errorSchemaRef, error.getDetail());
    }

    private static String statusOf(ErrorCode error) {
        int status = error.getStatus().value();
        return String.valueOf(status);
    }

    private static ApiResponses responsesOf(Operation operation) {
        ApiResponses responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }
        return responses;
    }

    private static Header retryAfterHeader() {
        StringSchema schema = new StringSchema();
        return new Header().description("Seconds to wait before retrying.").schema(schema);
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
            if (path.contains(SLUG)) {
                return true;
            }
        }
        return false;
    }
}
