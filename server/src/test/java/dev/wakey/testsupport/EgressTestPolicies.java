package dev.wakey.testsupport;

import dev.wakey.checks.egress.EgressPolicy;
import dev.wakey.checks.egress.EgressProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * Builds the egress policy from the shipped {@code application.yml}, so the requirement tests use
 * the ranges an instance actually reads instead of a second copy in the test.
 */
public final class EgressTestPolicies {

    private static final EgressProperties PROPERTIES = load();

    private EgressTestPolicies() {}

    public static EgressPolicy defaultPolicy() {
        return new EgressPolicy(PROPERTIES);
    }

    public static EgressPolicy allowingPrivateNetworks() {
        List<String> blockedRanges = PROPERTIES.blockedRanges();
        List<String> privateRanges = PROPERTIES.privateRanges();
        EgressProperties permissive = new EgressProperties(true, blockedRanges, privateRanges);
        return new EgressPolicy(permissive);
    }

    private static EgressProperties load() {
        try {
            YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
            ClassPathResource resource = new ClassPathResource("application.yml");
            List<PropertySource<?>> sources = loader.load("application", resource);
            Binder binder = new Binder(ConfigurationPropertySources.from(sources));
            return binder.bind("wakey.egress", Bindable.of(EgressProperties.class))
                    .orElseThrow(() -> new IllegalStateException("wakey.egress is not configured"));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
