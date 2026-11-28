package dev.wakey.executor.internal;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckExecutor;
import dev.wakey.checks.CheckFieldLimits;
import dev.wakey.checks.CheckFormDescriptor;
import dev.wakey.checks.CheckResult;
import dev.wakey.checks.CheckType;
import java.time.Clock;
import java.util.List;

/** The HTTP executor bean: describes the HTTP form and delegates one run to {@link HttpCheckRun}. */
final class HttpCheckExecutor implements CheckExecutor {

    private static final long TIMEOUT_MIN_SECONDS = 1L;

    private final HttpCheckRun run;

    HttpCheckExecutor(HttpCheckEnvironment environment, Clock clock, HttpCheckOutcome outcome) {
        this.run = new HttpCheckRun(environment, clock, outcome);
    }

    @Override
    public CheckType type() {
        return CheckType.HTTP;
    }

    @Override
    public CheckFormDescriptor formDescriptor() {
        return new CheckFormDescriptor(
                CheckType.HTTP,
                List.of(
                        new CheckFormDescriptor.Field(
                                "target",
                                CheckFormDescriptor.FieldType.URL,
                                true,
                                null,
                                (long) CheckFieldLimits.MAX_TARGET_LENGTH,
                                null),
                        new CheckFormDescriptor.Field(
                                "timeoutSeconds",
                                CheckFormDescriptor.FieldType.INTEGER,
                                true,
                                TIMEOUT_MIN_SECONDS,
                                null,
                                "s")));
    }

    @Override
    public CheckResult execute(Check check) {
        return run.execute(check);
    }
}
