package dev.wakey.security.login;

import dev.wakey.ratelimit.Decision;
import dev.wakey.ratelimit.RateLimit;
import dev.wakey.ratelimit.RateLimiter;
import dev.wakey.security.rejection.RejectReason;
import dev.wakey.security.rejection.RejectionResponder;
import dev.wakey.web.ApiPaths;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.util.HexFormat;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/** Limits the OIDC login entry points per client address; a denied attempt is a 429. */
@Slf4j
public final class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final RequestMatcher LOGIN_ATTEMPTS = new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(ApiPaths.OIDC_AUTHORIZATION_ALL),
            PathPatternRequestMatcher.pathPattern(ApiPaths.OIDC_CALLBACK));

    private static final String KEY_PREFIX = "login:";

    private static final int IPV6_ADDRESS_BYTES = 16;

    private static final int IPV6_PREFIX_BYTES = 8;

    private final RateLimiter limiter;

    private final RateLimit limit;

    private final RejectionResponder rejections;

    public LoginRateLimitFilter(RateLimiter limiter, RateLimit limit, RejectionResponder rejections) {
        this.limiter = limiter;
        this.limit = limit;
        this.rejections = rejections;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !LOGIN_ATTEMPTS.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String address = request.getRemoteAddr();
        Decision decision = limiter.tryAcquire(loginKey(address), limit);
        if (!decision.allowed()) {
            log.warn(
                    "login rate limit exceeded: reason={} address={} path={}",
                    RejectReason.RATE_LIMITED_LOGIN.getWireName(),
                    address,
                    request.getRequestURI());
            rejections.renderTooManyRequests(request, response, decision.retryAfter());
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * One IPv6 /64 shares a login limit: an ISP usually hands a client a whole /64, and a client can
     * freely rotate addresses inside it. IPv4 stays a single address, so there is nothing to group.
     */
    private static String loginKey(String address) {
        try {
            return KEY_PREFIX + normalizedAddress(address);
        } catch (IllegalArgumentException unparsed) {
            log.debug("client address is not an IP literal: address={}", address, unparsed);
            return KEY_PREFIX + address;
        }
    }

    private static String normalizedAddress(String address) {
        InetAddress parsed = InetAddress.ofLiteral(address);
        byte[] bytes = parsed.getAddress();
        if (bytes.length == IPV6_ADDRESS_BYTES) {
            String prefix = HexFormat.of().formatHex(bytes, 0, IPV6_PREFIX_BYTES);
            return "v6/" + prefix;
        }
        return "v4/" + parsed.getHostAddress();
    }
}
