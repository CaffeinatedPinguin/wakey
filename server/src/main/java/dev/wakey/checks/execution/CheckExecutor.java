package dev.wakey.checks.execution;

import dev.wakey.checks.Check;
import dev.wakey.checks.CheckType;

/**
 * One protocol the server can measure. A separate bean exists for every check type, and the registry
 * finds it by {@link CheckType} without a switch.
 */
public interface CheckExecutor {

    /** The check type this executor handles. */
    CheckType type();

    /** Runs one measurement of the check. The caller owns scheduling and storing the result. */
    CheckResult execute(Check check);
}
