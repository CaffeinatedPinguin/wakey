package dev.wakey.checks.egress;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

/**
 * The one egress address policy every check applies before it connects. A fixed floor from the JDK
 * rejects the addresses that are never a valid public target, and the configured CIDR lists add the
 * reserved, documentation, transition and cloud metadata ranges. Private networks pass only on an
 * instance that explicitly monitors a LAN; everything else stays blocked in every configuration.
 */
@Slf4j
public final class EgressPolicy {

    private static final int EMBEDDED_IPV4_OFFSET = 12;

    private static final IpAddressMatcher NAT64 = new IpAddressMatcher("64:ff9b::/96");

    private final boolean allowPrivateNetworks;
    private final List<IpAddressMatcher> blockedRanges;
    private final List<IpAddressMatcher> privateRanges;

    /** Builds every matcher once, so a single check never reparses the configured CIDR lists. */
    public EgressPolicy(EgressProperties properties) {
        this.allowPrivateNetworks = properties.allowPrivateNetworks();
        this.blockedRanges = matchers(properties.blockedRanges());
        this.privateRanges = matchers(properties.privateRanges());
    }

    /** Tells whether a single address may be used for an outgoing connection. */
    public boolean allows(InetAddress address) {
        if (!rejects(address)) {
            return true;
        }
        log.debug("Blocked egress to address {}", address.getHostAddress());
        return false;
    }

    /**
     * Tells whether every address of one name resolution may be used. One blocked address rejects
     * the whole answer, so a connection never falls back to a rejected address.
     */
    public boolean allowsAll(List<InetAddress> addresses) {
        return addresses.stream().allMatch(this::allows);
    }

    private boolean rejects(InetAddress address) {
        boolean blocked;
        if (isFixedFloorBlocked(address)) {
            blocked = true;
        } else {
            InetAddress checked = nat64Embedded(address);
            if (!checked.equals(address)) {
                blocked = rejects(checked);
            } else {
                String literal = address.getHostAddress();
                boolean privateBlocked = !allowPrivateNetworks && matches(privateRanges, literal);
                blocked = matches(blockedRanges, literal) || privateBlocked;
            }
        }
        return blocked;
    }

    private static boolean isFixedFloorBlocked(InetAddress address) {
        return address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isMulticastAddress();
    }

    private static InetAddress nat64Embedded(InetAddress address) {
        if (!NAT64.matches(address.getHostAddress())) {
            return address;
        }
        byte[] bytes = address.getAddress();
        byte[] embedded = Arrays.copyOfRange(bytes, EMBEDDED_IPV4_OFFSET, bytes.length);
        try {
            return InetAddress.getByAddress(embedded);
        } catch (UnknownHostException exception) {
            throw new IllegalStateException("Cannot unpack a NAT64 address", exception);
        }
    }

    private static boolean matches(List<IpAddressMatcher> matchers, String literal) {
        return matchers.stream().anyMatch(matcher -> matcher.matches(literal));
    }

    private static List<IpAddressMatcher> matchers(List<String> ranges) {
        return ranges.stream().map(IpAddressMatcher::new).toList();
    }
}
