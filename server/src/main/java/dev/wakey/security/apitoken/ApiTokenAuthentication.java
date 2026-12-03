package dev.wakey.security.apitoken;

import dev.wakey.tokens.TokenIdentity;
import dev.wakey.tokens.TokenScope;
import dev.wakey.web.actor.TokenScopedAuthentication;
import java.util.List;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** The authentication of a request that presented a valid {@code wk_} token. */
public final class ApiTokenAuthentication extends TokenScopedAuthentication {

    private static final long serialVersionUID = 1L;

    static final String SCOPE_PREFIX = "SCOPE_";

    private final transient TokenIdentity identity;

    @Getter
    private final transient String credentials = "";

    ApiTokenAuthentication(TokenIdentity identity) {
        super(identity.spaceSlug(), identity.ownerIssuer(), identity.ownerSubject(), authorities(identity));
        this.identity = identity;
    }

    TokenIdentity identity() {
        return identity;
    }

    @Override
    public Object getPrincipal() {
        return identity.ownerSubject();
    }

    private static List<GrantedAuthority> authorities(TokenIdentity identity) {
        TokenScope scope = identity.scope();
        GrantedAuthority authority = new SimpleGrantedAuthority(scopeAuthority(scope));
        return List.of(authority);
    }

    /** The one place of the scope authority prefix; a token's scope is its only authority. */
    public static String scopeAuthority(TokenScope scope) {
        return SCOPE_PREFIX + scope.name();
    }
}
