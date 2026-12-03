package dev.wakey.spaces.web.model;

import dev.wakey.spaces.validation.SpaceName;
import dev.wakey.spaces.validation.SpaceSlug;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** The desired state of a new space. */
@Schema(description = "The desired state of a new space")
public record CreateSpaceRequest(
        @Schema(
                description = "The stable space slug",
                example = "acme",
                minLength = SpaceSlug.MIN_LENGTH,
                maxLength = SpaceSlug.MAX_LENGTH,
                pattern = SpaceSlug.PATTERN,
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        String slug,

        @Schema(
                description = "The display name, 1-" + SpaceName.MAX_LENGTH + " characters after trimming",
                example = "Acme",
                maxLength = SpaceName.MAX_LENGTH)
        @NotNull
        String name) {}
