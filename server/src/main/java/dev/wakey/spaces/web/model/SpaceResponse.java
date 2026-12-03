package dev.wakey.spaces.web.model;

import dev.wakey.spaces.SpaceView;
import dev.wakey.spaces.member.SpaceRole;
import dev.wakey.spaces.validation.SpaceSlug;
import dev.wakey.web.ApiPaths;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import dev.wakey.web.paging.CursorCodec;
import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.springframework.web.util.UriComponentsBuilder;

/** A space as seen by the caller, with the caller's membership role. */
@Schema(description = "A space as seen by the caller")
public record SpaceResponse(
        @Schema(
                description = "The stable space slug",
                example = "acme",
                pattern = SpaceSlug.PATTERN,
                requiredMode = Schema.RequiredMode.REQUIRED)
        String slug,

        @Schema(description = "The display name", example = "Acme", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @Schema(
                description = "The version growing whenever the name changes",
                example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        long version,

        @Schema(
                description = "The caller's membership role, or null for an Admin who is not a member",
                requiredMode = Schema.RequiredMode.REQUIRED,
                implementation = SpaceRole.class,
                enumAsRef = true)
        @Nullable
        SpaceRole role) {

    public static SpaceResponse from(SpaceView view) {
        return new SpaceResponse(view.slug(), view.name(), view.version(), view.role());
    }

    public static String afterSlug(@Nullable String cursor) {
        if (cursor == null) {
            return "";
        }
        int maxCursorLength = CursorCodec.maxCursorLength(SpaceSlug.MAX_LENGTH);
        String sortValue = CursorCodec.decode(cursor, maxCursorLength);
        if (!SpaceSlug.isValid(sortValue)) {
            throw new ApiException(CommonError.INVALID_CURSOR);
        }
        return sortValue;
    }

    public static URI location(String slug) {
        return UriComponentsBuilder.fromPath(ApiPaths.SPACES)
                .pathSegment(slug)
                .build()
                .toUri();
    }
}
