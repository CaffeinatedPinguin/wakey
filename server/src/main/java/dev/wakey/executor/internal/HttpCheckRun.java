package dev.wakey.executor.internal;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckResult;
import dev.wakey.executor.internal.HttpCheckOutcome.FailureCause;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/**
 * Runs one HTTP check: resolves the name once, validates the whole answer against the injected
 * egress policy, pins an approved address and reports the status, protocol and phase timeline.
 * When a pinned address does not connect, the next approved address is tried within the budget.
 */
@Slf4j
final class HttpCheckRun {

    private static final int HTTPS_PORT = 443;

    private static final int HTTP_PORT = 80;

    private final HttpCheckEnvironment environment;

    private final Clock clock;

    private final HttpCheckOutcome outcome;

    HttpCheckRun(HttpCheckEnvironment environment, Clock clock, HttpCheckOutcome outcome) {
        this.environment = environment;
        this.clock = clock;
        this.outcome = outcome;
    }

    CheckResult execute(Check check) {
        HttpCheckOutcome.Start start = outcome.start(clock);
        HttpCheckPhases phases = new HttpCheckPhases();
        String target = maskUserInfo(check.target());
        CheckResult result;
        try {
            result = run(check, start, phases);
        } catch (IllegalStateException exception) {
            result = failedRun(check, start, phases, exception);
        } catch (IllegalArgumentException exception) {
            log.debug("Check {} has an invalid target {}", check.id(), target, exception);
            result = outcome.failure(start, phases, FailureCause.LOCAL_NETWORK_ERROR);
        }
        return result;
    }

    private CheckResult failedRun(
            Check check, HttpCheckOutcome.Start start, HttpCheckPhases phases, IllegalStateException exception) {
        if (Thread.currentThread().isInterrupted()) {
            throw exception;
        }
        FailureCause reason = HttpCheckFailure.lookupCause(exception.getCause());
        if (reason == null) {
            reason = FailureCause.BUDGET_EXHAUSTED;
        }
        String target = maskUserInfo(check.target());
        log.debug("Check {} failed on target {}", check.id(), target, exception);
        return outcome.failure(start, phases, reason);
    }

    private CheckResult run(Check check, HttpCheckOutcome.Start start, HttpCheckPhases phases) {
        URI target = URI.create(check.target());
        int timeoutSeconds = check.timeoutSeconds();
        Duration budget = Duration.ofSeconds(timeoutSeconds);
        RunState state = new RunState(check, target, start, budget, phases);
        List<InetAddress> addresses = lookup(state);
        CheckResult result;
        if (addresses.isEmpty()) {
            result = outcome.failure(start, phases, FailureCause.DNS_NOT_FOUND);
        } else if (!environment.addressPolicy().test(addresses)) {
            log.debug("Check {} refused a DNS answer with a blocked address", check.id());
            result = outcome.failure(start, phases, FailureCause.BLOCKED_EGRESS);
        } else {
            result = exchange(state, addresses);
        }
        return result;
    }

    private List<InetAddress> lookup(RunState state) {
        try {
            long startedNanos = state.start().startedNanos();
            Duration dnsBudget = remaining(startedNanos, state.budget());
            String host = hostOf(state.target());
            return environment.lookup().apply(host, dnsBudget);
        } finally {
            state.phases().dnsFinished();
        }
    }

    private CheckResult exchange(RunState state, List<InetAddress> addresses) {
        FailureCause lastFailure = FailureCause.BUDGET_EXHAUSTED;
        Check check = state.check();
        @Nullable CheckResult result = null;
        for (InetAddress address : addresses) {
            long startedNanos = state.start().startedNanos();
            @Nullable Duration timeout = remainingOrNull(startedNanos, state.budget());
            if (timeout == null) {
                log.debug("Check {} has no budget left for the next address", check.id());
                break;
            }
            HttpCheckCall.Outcome outcome = call(state, address, timeout);
            if (outcome instanceof HttpCheckCall.Success success) {
                result = success(state, success.result());
                break;
            }
            lastFailure = ((HttpCheckCall.Failure) outcome).cause();
            String hostAddress = address.getHostAddress();
            log.debug("Check {} could not use address {}: {}", check.id(), hostAddress, lastFailure);
            if (!lastFailure.tryNextAddress()) {
                break;
            }
        }
        if (result == null) {
            result = outcome.failure(state.start(), state.phases(), lastFailure);
        }
        return result;
    }

    private HttpCheckCall.Outcome call(RunState state, InetAddress address, Duration timeout) {
        URI target = state.target();
        InetSocketAddress pinned = new InetSocketAddress(address, portOf(target));
        HttpCheckCall call = new HttpCheckCall(environment.sslContext(), environment.resolverGroups());
        return call.execute(target, pinned, timeout, state.phases());
    }

    private CheckResult success(RunState state, HttpCheckCall.Result exchange) {
        Check check = state.check();
        CheckResult result = outcome.success(state.start(), exchange, state.phases());
        log.debug(
                "Check {} finished with state {} and status {} in {} ms",
                check.id(),
                result.state(),
                result.httpStatus(),
                result.durationMs());
        return result;
    }

    private static String hostOf(URI target) {
        String host = target.getHost();
        if (host == null) {
            throw new IllegalArgumentException("Check target has no host");
        }
        boolean bracketed = host.startsWith("[") && host.endsWith("]");
        return bracketed ? host.substring(1, host.length() - 1) : host;
    }

    private static int portOf(URI target) {
        int port = target.getPort();
        if (port >= 0) {
            return port;
        }
        boolean secure = "https".equalsIgnoreCase(target.getScheme());
        return secure ? HTTPS_PORT : HTTP_PORT;
    }

    private static Duration remaining(long startedNanos, Duration budget) {
        @Nullable Duration left = remainingOrNull(startedNanos, budget);
        if (left == null) {
            throw new IllegalStateException("Check budget exhausted");
        }
        return left;
    }

    private static @Nullable Duration remainingOrNull(long startedNanos, Duration budget) {
        long leftNanos = budget.toNanos() - (System.nanoTime() - startedNanos);
        if (leftNanos <= 0) {
            return null;
        }
        return Duration.ofNanos(leftNanos);
    }

    /** Keeps a target log line free of the credentials a URL may carry before the host. */
    static String maskUserInfo(String target) {
        String masked;
        try {
            URI uri = URI.create(target);
            @Nullable String userInfo = uri.getRawUserInfo();
            masked = userInfo == null ? target : target.replace(userInfo + "@", "");
        } catch (IllegalArgumentException exception) {
            log.debug("Cannot parse the target while masking its user info", exception);
            masked = "<invalid target>";
        }
        return masked;
    }

    /** The input of one run that every step shares. */
    private record RunState(
            Check check, URI target, HttpCheckOutcome.Start start, Duration budget, HttpCheckPhases phases) {}
}
