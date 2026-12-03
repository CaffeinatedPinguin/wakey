package dev.wakey.checks;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.checks.execution.CheckExecutor;
import dev.wakey.checks.execution.CheckSchedule;
import dev.wakey.testsupport.PostgresIntegrationTest;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CheckScheduleContextTest extends PostgresIntegrationTest {

    /**
     * TCP and CERTIFICATE checks are deferred to stages 1h and 1i. A new check type without an
     * executor fails here, so the scheduler never silently ignores it.
     */
    private static final Set<CheckType> DEFERRED = Set.of(CheckType.TCP, CheckType.CERTIFICATE);

    @Test
    void everyCheckTypeHasAnExecutorOrIsDeferred() {
        // given
        CheckSchedule schedule = bean(CheckSchedule.class);
        List<CheckType> registered = applicationContext().getBeansOfType(CheckExecutor.class).values().stream()
                .map(CheckExecutor::type)
                .toList();

        // when
        // then
        assertThat(registered).doesNotHaveDuplicates();
        for (CheckType type : CheckType.values()) {
            if (DEFERRED.contains(type)) {
                assertThat(schedule.supportedTypes()).doesNotContain(type);
            } else {
                CheckExecutor executor = schedule.executorFor(type);
                assertThat(executor.type()).isEqualTo(type);
            }
        }
    }
}
