package dev.wakey.executor.internal;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.CheckType;
import dev.wakey.checks.egress.EgressPolicy;
import dev.wakey.checks.execution.CheckExecutor;
import dev.wakey.checks.execution.CheckResult;
import dev.wakey.checks.execution.ErrorCategory;
import dev.wakey.executor.internal.HttpCheckFailure.FailureCause;
import java.net.InetAddress;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * The HTTP executor: it resolves the name once, checks the whole answer against the egress policy,
 * pins an approved address and reports the status, protocol and phase timeline. When a pinned
 * address does not connect, the next approved address is tried within the budget.
 */
@Slf4j
@RequiredArgsConstructor
final class HttpCheckExecutor implements CheckExecutor {

    private static final int LAST_REDIRECT_STATUS = 399;

    private final EgressPolicy egressPolicy;

    private final HttpDnsLookup dnsLookup;

    private final HttpCheckCall call;

    private final Clock clock;

    private final ObjectMapper objectMapper;

    @Override
    public CheckType type() {
        return CheckType.HTTP;
    }

    @Override
    public CheckResult execute(Check check) {
        HttpCheckPhases phases = new HttpCheckPhases(clock.instant());
        CheckResult result;
        try {
            result = run(check, phases);
        } catch (IllegalStateException exception) {
            result = failedRun(check, phases, exception);
        } catch (IllegalArgumentException exception) {
            String target = maskUserInfo(check.target());
            log.debug("Check {} has an invalid target {}", check.id(), target, exception);
            result = failure(phases, FailureCause.LOCAL_NETWORK_ERROR);
        }
        return result;
    }

    private CheckResult failedRun(Check check, HttpCheckPhases phases, IllegalStateException exception) {
        if (Thread.currentThread().isInterrupted()) {
            throw exception;
        }
        FailureCause reason = HttpCheckFailure.lookupCause(exception.getCause());
        if (reason == null) {
            reason = FailureCause.BUDGET_EXHAUSTED;
        }
        String target = maskUserInfo(check.target());
        log.debug("Check {} failed on target {}", check.id(), target, exception);
        return failure(phases, reason);
    }

    private CheckResult run(Check check, HttpCheckPhases phases) {
        URI target = URI.create(check.target());
        Duration budget = Duration.ofSeconds(check.timeoutSeconds());
        RunState state = new RunState(check, phases, target, budget);
        List<InetAddress> addresses = lookup(state);
        CheckResult result;
        if (addresses.isEmpty()) {
            result = failure(phases, FailureCause.DNS_NOT_FOUND);
        } else if (!egressPolicy.allowsAll(addresses)) {
            log.debug("Check {} refused a DNS answer with a blocked address", check.id());
            result = failure(phases, FailureCause.BLOCKED_EGRESS);
        } else {
            result = exchange(state, addresses);
        }
        return result;
    }

    private List<InetAddress> lookup(RunState state) {
        try {
            @Nullable Duration dnsBudget = state.phases().remaining(state.budget());
            if (dnsBudget == null) {
                throw new IllegalStateException("Check budget exhausted");
            }
            String host = hostOf(state.target());
            return dnsLookup.resolve(host, dnsBudget);
        } finally {
            state.phases().dnsFinished();
        }
    }

    private CheckResult exchange(RunState state, List<InetAddress> addresses) {
        FailureCause lastFailure = FailureCause.BUDGET_EXHAUSTED;
        Check check = state.check();
        @Nullable CheckResult result = null;
        for (InetAddress address : addresses) {
            @Nullable Duration timeout = state.phases().remaining(state.budget());
            if (timeout == null) {
                log.debug("Check {} has no budget left for the next address", check.id());
                break;
            }
            HttpCheckCall.Outcome answer = call.execute(state.target(), address, timeout, state.phases());
            @Nullable FailureCause cause = answer.failure();
            if (cause == null) {
                result = success(state, answer);
                break;
            }
            lastFailure = cause;
            String hostAddress = address.getHostAddress();
            log.debug("Check {} could not use address {}: {}", check.id(), hostAddress, cause);
            if (!cause.tryNextAddress()) {
                break;
            }
        }
        if (result == null) {
            result = failure(state.phases(), lastFailure);
        }
        return result;
    }

    private CheckResult success(RunState state, HttpCheckCall.Outcome answer) {
        Check check = state.check();
        HttpCheckPhases phases = state.phases();
        int status = answer.status();
        boolean up = status >= 200 && status <= LAST_REDIRECT_STATUS;
        var newState = up ? CheckState.UP : CheckState.DOWN;
        var category = up ? null : ErrorCategory.TARGET_DOWN;
        String phasesJson = phasesJson(phases);
        int durationMs = durationMs(phases);
        log.debug("Check {} finished with state {} and status {} in {} ms", check.id(), newState, status, durationMs);
        return new CheckResult(
                null, phases.checkedAt(), newState, category, status, durationMs, answer.protocolVersion(), phasesJson);
    }

    private CheckResult failure(HttpCheckPhases phases, FailureCause cause) {
        String phasesJson = phasesJson(phases);
        int durationMs = durationMs(phases);
        return new CheckResult(
                null, phases.checkedAt(), cause.state(), cause.category(), null, durationMs, null, phasesJson);
    }

    private @Nullable String phasesJson(HttpCheckPhases phases) {
        try {
            return objectMapper.writeValueAsString(phases.data());
        } catch (JacksonException exception) {
            log.debug("Cannot serialize check phases", exception);
            return null;
        }
    }

    private static int durationMs(HttpCheckPhases phases) {
        long millis = phases.totalMillis();
        return (int) Math.min(millis, Integer.MAX_VALUE);
    }

    private static String hostOf(URI target) {
        String host = target.getHost();
        if (host == null) {
            throw new IllegalArgumentException("Check target has no host");
        }
        boolean bracketed = host.startsWith("[") && host.endsWith("]");
        return bracketed ? host.substring(1, host.length() - 1) : host;
    }

    /** Keeps a target log line free of the credentials a URL may carry before the host. */
    static String maskUserInfo(String target) {
        String masked;
        try {
            masked = UriComponentsBuilder.fromUriString(target).userInfo(null).toUriString();
        } catch (IllegalArgumentException exception) {
            log.debug("Cannot parse the target while masking its user info", exception);
            masked = "<invalid target>";
        }
        return masked;
    }

    /** The input of one run that every step shares. */
    private record RunState(Check check, HttpCheckPhases phases, URI target, Duration budget) {}
}
