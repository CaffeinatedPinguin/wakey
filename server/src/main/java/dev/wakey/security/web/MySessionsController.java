package dev.wakey.security.web;

import dev.wakey.security.session.UserSessions;
import dev.wakey.web.actor.SessionUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The HTTP adapter for the browser sessions of the caller. Session-only by design, so an API token
 * is rejected by the shared session actor before any rule runs.
 */
@RestController
@RequiredArgsConstructor
final class MySessionsController {

    private static final String ERROR_MEDIA_TYPE = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    private final UserSessions sessions;

    @Operation(operationId = "listMySessions", summary = "List the active sessions of the caller")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @SessionOperation
    @GetMapping(path = MePaths.SESSIONS, produces = MediaType.APPLICATION_JSON_VALUE)
    List<SessionResponse> listMySessions(SessionUser session, HttpSession httpSession) {
        List<UserSessions.SessionView> views = sessions.list(session.user(), httpSession.getId());
        return views.stream().map(SessionResponse::from).toList();
    }

    @Operation(operationId = "revokeMySession", summary = "End one of the caller's sessions")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "The session was ended."),
        @ApiResponse(
                responseCode = "404",
                description = "The session was not found.",
                content =
                        @Content(mediaType = ERROR_MEDIA_TYPE, schema = @Schema(implementation = ProblemDetail.class)))
    })
    @SessionOperation
    @DeleteMapping(path = MePaths.SESSION)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeMySession(
            @Parameter(
                            description = "The opaque session identifier",
                            required = true,
                            schema = @Schema(type = "string"))
                    @PathVariable
                    String id,
            SessionUser session) {
        sessions.revoke(session.user(), id);
    }

    @Operation(operationId = "revokeMyOtherSessions", summary = "End every other session of the caller")
    @ApiResponse(responseCode = "204", description = "Every other session was ended.")
    @SessionOperation
    @DeleteMapping(path = MePaths.SESSIONS)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeMyOtherSessions(SessionUser session, HttpSession httpSession) {
        sessions.revokeOthers(session.user(), httpSession.getId());
    }

    record SessionResponse(String id, Instant createdAt, Instant lastUsedAt, Instant expiresAt, boolean current) {

        static SessionResponse from(UserSessions.SessionView view) {
            return new SessionResponse(
                    view.id(), view.createdAt(), view.lastUsedAt(), view.expiresAt(), view.current());
        }
    }
}
