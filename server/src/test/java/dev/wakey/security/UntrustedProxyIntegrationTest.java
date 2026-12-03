package dev.wakey.security;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.ratelimit.RateLimitProperties;
import dev.wakey.testsupport.SecurityIntegrationTest;
import dev.wakey.web.error.CommonError;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Enumeration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * The default configuration trusts only a loopback proxy. A connection from a local address outside
 * the loopback is therefore an untrusted source, so it proves the forwarded header changes nothing.
 */
class UntrustedProxyIntegrationTest extends SecurityIntegrationTest {

    private static final String LOGIN_ATTEMPT_PATH = "/oauth2/authorization/oidc";

    private static final int TOO_MANY_REQUESTS =
            CommonError.TOO_MANY_REQUESTS.getStatus().value();

    @LocalServerPort
    private int port;

    @Test
    void aForwardedHeaderFromAnUntrustedAddressIsIgnored() throws Exception {
        // given a login limit drained for an untrusted connection address, with a forwarded name
        InetAddress source = untrustedSource();
        String firstForwarded = "198.51.100.30";
        String secondForwarded = "198.51.100.31";
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpResponse<String> rejected = exhaustLogin(client, source, firstForwarded);

        // when the same source names another client in the header
        HttpResponse<String> otherForwardedClient = attemptLogin(client, source, secondForwarded);

        // then the connection address keeps counting, so the header changed nothing
        assertThat(rejected.statusCode()).isEqualTo(TOO_MANY_REQUESTS);
        assertThat(otherForwardedClient.statusCode()).isEqualTo(TOO_MANY_REQUESTS);
    }

    private HttpResponse<String> exhaustLogin(HttpClient client, InetAddress source, String forwardedFor)
            throws Exception {
        int capacity = bean(RateLimitProperties.class).login().capacity();
        HttpResponse<String> response = attemptLogin(client, source, forwardedFor);
        for (int attempt = 0; attempt < capacity && response.statusCode() != TOO_MANY_REQUESTS; attempt++) {
            response = attemptLogin(client, source, forwardedFor);
        }
        assertThat(response.statusCode()).isEqualTo(TOO_MANY_REQUESTS);
        return response;
    }

    private HttpResponse<String> attemptLogin(HttpClient client, InetAddress source, String forwardedFor)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(loginUri(source))
                .header("X-Forwarded-For", forwardedFor)
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI loginUri(InetAddress source) {
        String host = source.getHostAddress();
        if (source instanceof Inet6Address) {
            host = "[" + host + "]";
        }
        return URI.create("http://" + host + ":" + port + LOGIN_ATTEMPT_PATH);
    }

    private static InetAddress untrustedSource() throws IOException {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        InetAddress fallback = null;
        while (interfaces.hasMoreElements()) {
            NetworkInterface networkInterface = interfaces.nextElement();
            if (!networkInterface.isUp() || networkInterface.isLoopback()) {
                continue;
            }
            Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress address = addresses.nextElement();
                if (address.isLoopbackAddress() || address.isLinkLocalAddress()) {
                    continue;
                }
                if (address instanceof Inet4Address) {
                    return address;
                }
                fallback = address;
            }
        }
        if (fallback != null) {
            return fallback;
        }
        throw new AssertionError("the test host has no non-loopback address");
    }
}
