package dev.wakey.checks;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.testsupport.PostgresIntegrationTest;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CheckExecutorsContextTest extends PostgresIntegrationTest {

    /**
     * TCP and CERTIFICATE checks are deferred to stages 1h and 1i. A new check type without an
     * executor fails here, so the scheduler never silently ignores it.
     */
    private static final Set<CheckType> DEFERRED = Set.of(CheckType.TCP, CheckType.CERTIFICATE);

    @Test
    void everyCheckTypeHasAnExecutorOrIsDeferred() {
        // given
        CheckExecutors executors = bean(CheckExecutors.class);

        // when
        // then
        for (CheckType type : CheckType.values()) {
            if (DEFERRED.contains(type)) {
                assertThat(executors.supportedTypes()).doesNotContain(type);
            } else {
                CheckExecutor executor = executors.executorFor(type);
                assertThat(executor.type()).isEqualTo(type);
            }
        }
    }
}
