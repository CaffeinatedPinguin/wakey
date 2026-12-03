package dev.wakey.security.apitoken;

import java.util.List;
import lombok.Getter;
import org.springframework.security.authentication.AbstractAuthenticationToken;

/** An unauthenticated API token secret presented in an {@code Authorization: Bearer} header. */
final class ApiTokenRequest extends AbstractAuthenticationToken {

    private static final long serialVersionUID = 1L;

    private final transient String secret;

    @Getter
    private final transient String credentials = "";

    ApiTokenRequest(String secret) {
        super(List.of());
        this.secret = secret;
    }

    String secret() {
        return secret;
    }

    @Override
    public Object getPrincipal() {
        return "";
    }
}
