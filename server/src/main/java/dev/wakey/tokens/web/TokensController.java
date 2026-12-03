package dev.wakey.tokens.web;

import dev.wakey.spaces.access.SpaceReader;
import dev.wakey.tokens.ApiTokens;
import dev.wakey.tokens.CreatedToken;
import dev.wakey.tokens.TokenOptions;
import dev.wakey.tokens.TokenOwner;
import dev.wakey.web.actor.SessionUser;
import dev.wakey.web.paging.CursorPage;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The HTTP adapter for API tokens; all access rules and validation live in the tokens module.
 * These endpoints accept a session only, so a token cannot mint or revoke tokens.
 */
@RestController
@Tag(name = "tokens")
@RequiredArgsConstructor
final class TokensController {

    private final ApiTokens tokens;

    @CreateTokenOperation
    ResponseEntity<CreateTokenResponse> createToken(
            @PathVariable String slug,
            SpaceReader reader,
            SessionUser session,
            @Valid @RequestBody CreateTokenRequest request) {
        TokenOptions options = new TokenOptions(request.scope(), request.expiresAt());
        CreatedToken created = tokens.create(owner(session), slug, request.name(), options);
        return ResponseEntity.status(HttpStatus.CREATED).body(CreateTokenResponse.from(created));
    }

    @ListTokensOperation
    CursorPage<TokenSummary> listTokens(@PathVariable String slug, SpaceReader reader, SessionUser session) {
        List<TokenSummary> summaries = tokens.list(owner(session), slug).stream()
                .map(TokenSummary::from)
                .toList();
        return new CursorPage<>(summaries, null);
    }

    @RevokeTokenOperation
    ResponseEntity<Void> revokeToken(
            @PathVariable String slug, @PathVariable UUID id, SpaceReader reader, SessionUser session) {
        tokens.revoke(owner(session), slug, id);
        return ResponseEntity.noContent().build();
    }

    private static TokenOwner owner(SessionUser session) {
        var user = session.user();
        return new TokenOwner(user.issuer(), user.subject());
    }
}
