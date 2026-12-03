package dev.wakey.spaces;

import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.validation.SpaceName;
import dev.wakey.spaces.validation.SpaceSlug;
import dev.wakey.web.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/** The error codes of the spaces module: slugs and member fields. */
@Getter
@RequiredArgsConstructor
public enum SpaceError implements ErrorCode {
    SLUG_TAKEN(HttpStatus.CONFLICT, "A space with that slug already exists."),
    INVALID_NAME(
            HttpStatus.BAD_REQUEST,
            "A name must have 1-"
                    + SpaceName.MAX_LENGTH
                    + " characters without control or bidirectional formatting characters."),
    INVALID_SLUG(
            HttpStatus.BAD_REQUEST,
            "A space slug must have "
                    + SpaceSlug.MIN_LENGTH
                    + "-"
                    + SpaceSlug.MAX_LENGTH
                    + " lowercase letters, digits or hyphens, start with a letter and end with a letter or digit."),
    INVALID_SUBJECT(
            HttpStatus.BAD_REQUEST,
            "A member subject must have 1-"
                    + SpaceMember.SUBJECT_MAX_LENGTH
                    + " characters without control or bidirectional formatting characters."),
    INVALID_ISSUER(
            HttpStatus.BAD_REQUEST,
            "A member issuer must have 1-"
                    + SpaceMember.ISSUER_MAX_LENGTH
                    + " characters without control or bidirectional formatting characters.");

    private final HttpStatus status;

    private final String detail;
}
