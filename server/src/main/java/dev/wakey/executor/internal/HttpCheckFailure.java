package dev.wakey.executor.internal;

import dev.wakey.executor.internal.HttpCheckOutcome.FailureCause;
import io.netty.channel.ConnectTimeoutException;
import io.netty.handler.timeout.ReadTimeoutException;
import io.netty.resolver.dns.DnsNameResolverTimeoutException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.security.GeneralSecurityException;
import java.util.concurrent.TimeoutException;
import javax.net.ssl.SSLException;
import org.jspecify.annotations.Nullable;

/** Maps the standard exceptions of one check step to why the check produced no answer. */
final class HttpCheckFailure {

    private HttpCheckFailure() {}

    static FailureCause classifyNetwork(Throwable error, boolean connected) {
        FailureCause reason;
        if (isTimeout(error)) {
            reason = FailureCause.TARGET_TIMEOUT;
        } else if (hasCause(error, SSLException.class) || hasCause(error, GeneralSecurityException.class)) {
            reason = FailureCause.TARGET_TLS_ERROR;
        } else if (hasCause(error, NoRouteToHostException.class)) {
            reason = FailureCause.LOCAL_NETWORK_ERROR;
        } else if (hasCause(error, ConnectException.class)) {
            reason = FailureCause.TARGET_REFUSED;
        } else {
            reason = connected ? FailureCause.TARGET_REFUSED : FailureCause.LOCAL_NETWORK_ERROR;
        }
        return reason;
    }

    private static boolean isTimeout(Throwable error) {
        return hasCause(error, ConnectTimeoutException.class)
                || hasCause(error, TimeoutException.class)
                || hasCause(error, SocketTimeoutException.class)
                || hasCause(error, ReadTimeoutException.class);
    }

    /** The DNS cause of a lookup failure, or null when the failure is not a DNS lookup. */
    static @Nullable FailureCause lookupCause(@Nullable Throwable error) {
        @Nullable FailureCause reason = null;
        if (error != null) {
            if (hasCause(error, DnsNameResolverTimeoutException.class)) {
                reason = FailureCause.DNS_FAILURE;
            } else if (hasCause(error, UnknownHostException.class)) {
                reason = FailureCause.DNS_NOT_FOUND;
            } else {
                reason = FailureCause.DNS_FAILURE;
            }
        }
        return reason;
    }

    static boolean hasCause(@Nullable Throwable error, Class<? extends Throwable> type) {
        @Nullable Throwable current = error;
        while (current != null) {
            if (type.isInstance(current)) {
                return true;
            }
            Throwable next = current.getCause();
            current = next == current ? null : next;
        }
        return false;
    }
}
