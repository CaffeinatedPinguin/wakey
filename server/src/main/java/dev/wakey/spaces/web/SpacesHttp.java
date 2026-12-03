package dev.wakey.spaces.web;

import dev.wakey.spaces.member.SpaceMember;
import dev.wakey.spaces.member.SpaceMemberId;
import dev.wakey.web.ApiPaths;
import dev.wakey.web.error.ApiException;
import dev.wakey.web.error.CommonError;
import dev.wakey.web.paging.CursorCodec;
import org.jspecify.annotations.Nullable;

/** The cursor and link helpers of the spaces HTTP surface. */
public final class SpacesHttp {

    public static final String PATH = ApiPaths.SPACES;

    static final String MEMBERS_PATH = ApiPaths.SPACE + "/members";

    /** A member identity forbids control characters, so a newline is a safe sort-key separator. */
    private static final String MEMBER_SEPARATOR = "\n";

    private static final int MAX_MEMBER_SORT_KEY_LENGTH =
            SpaceMember.ISSUER_MAX_LENGTH + MEMBER_SEPARATOR.length() + SpaceMember.SUBJECT_MAX_LENGTH;

    private static final int MAX_MEMBER_CURSOR_LENGTH = CursorCodec.maxCursorLength(MAX_MEMBER_SORT_KEY_LENGTH);

    private SpacesHttp() {}

    static String memberSortKey(SpaceMember member) {
        return member.issuer() + MEMBER_SEPARATOR + member.subject();
    }

    static SpaceMemberId afterMember(@Nullable String cursor) {
        if (cursor == null) {
            return new SpaceMemberId("", "");
        }
        return decodeMember(CursorCodec.decode(cursor, MAX_MEMBER_CURSOR_LENGTH));
    }

    private static SpaceMemberId decodeMember(String key) {
        int separator = key.indexOf(MEMBER_SEPARATOR);
        if (separator < 1) {
            throw new ApiException(CommonError.INVALID_CURSOR);
        }
        String issuer = key.substring(0, separator);
        String subject = key.substring(separator + MEMBER_SEPARATOR.length());
        if (!SpaceMember.isValidIssuer(issuer) || !SpaceMember.isValidSubject(subject)) {
            throw new ApiException(CommonError.INVALID_CURSOR);
        }
        return new SpaceMemberId(issuer, subject);
    }
}
