package dev.wakey.checks.domain;

import dev.wakey.checks.CheckOutcome;
import dev.wakey.checks.CheckResult;
import dev.wakey.checks.CheckState;
import dev.wakey.checks.ErrorCategory;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Decides the effective state of a check from one result and whether the check still needs a
 * configuration review. A location network error never makes the target down, and a check without
 * any successful result stays marked for a configuration review.
 */
public final class CheckStatePolicy {

    /** Categories that prove the target was measured, even when it answered that it is down. */
    private static final Set<ErrorCategory> SUCCESSFUL_CATEGORIES = Set.of(ErrorCategory.TARGET_DOWN);

    /** Categories that do not prove the target was reachable. */
    private static final Set<ErrorCategory> UNSUCCESSFUL_CATEGORIES =
            Set.of(ErrorCategory.LOCATION_NETWORK, ErrorCategory.AUTH);

    private CheckStatePolicy() {}

    public static CheckOutcome evaluate(CheckResult result, boolean hasSuccessfulResult) {
        boolean successful = isSuccessful(result.errorCategory());
        boolean needsConfigurationReview = !hasSuccessfulResult && !successful;
        CheckState state = needsConfigurationReview ? CheckState.UNKNOWN : stateOf(result);
        return new CheckOutcome(state, needsConfigurationReview);
    }

    /** The state this result contributes; a location network error can never prove the target down. */
    public static CheckState stateOf(CheckResult result) {
        if (result.errorCategory() == ErrorCategory.LOCATION_NETWORK) {
            return CheckState.UNKNOWN;
        }
        return result.state();
    }

    /**
     * A result is successful when the measurement itself worked: either the target answered
     * (including a target-down answer) or the check passed. Location and authentication failures do
     * not prove that the target is reachable.
     */
    public static boolean isSuccessful(@Nullable ErrorCategory category) {
        return category == null || SUCCESSFUL_CATEGORIES.contains(category);
    }

    /** The categories that still count as a successful measurement. */
    public static Set<ErrorCategory> successfulCategories() {
        return SUCCESSFUL_CATEGORIES;
    }

    /** The categories that do not prove the measurement succeeded. */
    public static Set<ErrorCategory> unsuccessfulCategories() {
        return UNSUCCESSFUL_CATEGORIES;
    }
}
