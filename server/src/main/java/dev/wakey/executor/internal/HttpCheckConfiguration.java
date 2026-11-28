package dev.wakey.executor.internal;

import dev.wakey.checks.CheckExecutor;
import dev.wakey.checks.EgressPolicy;
import dev.wakey.checks.EgressProperties;
import io.netty.handler.ssl.ApplicationProtocolConfig;
import io.netty.handler.ssl.ApplicationProtocolNames;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import java.time.Clock;
import javax.net.ssl.SSLException;
import javax.net.ssl.TrustManagerFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * Wires the HTTP executor to the production DNS lookup, clock, address policy and JSON mapper, and
 * builds the one egress policy that every check shares.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({EgressProperties.class, HttpDnsLookup.DnsLookupProperties.class})
class HttpCheckConfiguration {

    private static final ApplicationProtocolConfig ALPN = new ApplicationProtocolConfig(
            ApplicationProtocolConfig.Protocol.ALPN,
            ApplicationProtocolConfig.SelectorFailureBehavior.NO_ADVERTISE,
            ApplicationProtocolConfig.SelectedListenerFailureBehavior.ACCEPT,
            ApplicationProtocolNames.HTTP_2,
            ApplicationProtocolNames.HTTP_1_1);

    @Bean
    EgressPolicy egressPolicy(EgressProperties properties) {
        return new EgressPolicy(properties);
    }

    @Bean(destroyMethod = "close")
    HttpDnsLookup httpDnsLookup(HttpDnsLookup.DnsLookupProperties properties) {
        return new HttpDnsLookup(properties.queryTimeoutMargin());
    }

    @Bean
    HttpCheckEnvironment httpCheckEnvironment(EgressPolicy egressPolicy, HttpDnsLookup dnsLookup) throws SSLException {
        return new HttpCheckEnvironment(egressPolicy::allowsAll, dnsLookup::resolve, clientSslContext());
    }

    @Bean
    CheckExecutor httpCheckExecutor(HttpCheckEnvironment environment, Clock clock, ObjectMapper objectMapper) {
        HttpCheckOutcome outcome = new HttpCheckOutcome(objectMapper);
        return new HttpCheckExecutor(environment, clock, outcome);
    }

    /**
     * The one TLS client context of a check: ALPN for HTTP/2 and host name verification. Tests pass
     * their own trust manager; production keeps the JDK defaults.
     */
    static SslContext clientSslContext() throws SSLException {
        return clientSslContext(null);
    }

    static SslContext clientSslContext(@Nullable TrustManagerFactory trustManager) throws SSLException {
        SslContextBuilder builder =
                SslContextBuilder.forClient().applicationProtocolConfig(ALPN).endpointIdentificationAlgorithm("HTTPS");
        if (trustManager != null) {
            builder.trustManager(trustManager);
        }
        return builder.build();
    }
}
