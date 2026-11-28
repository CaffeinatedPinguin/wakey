package dev.wakey.web;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

/**
 * Documents every error answer of the public contract as one RFC 9457 body: the shared {@code
 * 401}, the {@code 404} of every operation that reads a {@code {slug}}, and every other {@code
 * 4xx}/{@code 5xx} answer declared by an operation annotation.
 */
final class OpenApiErrorResponses implements GlobalOperationCustomizer {

    private static final String UNAUTHORIZED = statusCode(CommonError.UNAUTHENTICATED);

    private static final String NOT_FOUND = statusCode(CommonError.NOT_FOUND);

    private static final int STATUS_CODE_LENGTH = 3;

    private final String errorSchemaRef;

    OpenApiErrorResponses(String errorSchemaRef) {
        this.errorSchemaRef = errorSchemaRef;
    }

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        ApiResponses responses = ensureResponses(operation);
        addMissingError(responses, UNAUTHORIZED, CommonError.UNAUTHENTICATED.getDetail());
        if (readsSlug(handlerMethod)) {
            addMissingError(responses, NOT_FOUND, CommonError.NOT_FOUND.getDetail());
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
