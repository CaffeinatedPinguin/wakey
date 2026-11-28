package dev.wakey.checks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import dev.wakey.checks.internal.CheckStore;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CheckScheduleTest {

    @Test
    void everyCheckTypeHasOneExecutor() {
        // given
        List<CheckExecutor> executors = new ArrayList<>();
        for (CheckType type : CheckType.values()) {
            executors.add(new FakeExecutor(type));
        }
        CheckSchedule schedule = new CheckSchedule(mock(CheckStore.class), executors);

        // when
        List<CheckType> resolved = new ArrayList<>();
        for (CheckType type : CheckType.values()) {
            CheckExecutor executor = schedule.executorFor(type);
            resolved.add(executor.type());
        }

        // then
        assertThat(resolved).containsExactly(CheckType.values());
    }

    @Test
    void aMissingExecutorIsReportedWithItsType() {
        // given
        CheckSchedule schedule = new CheckSchedule(mock(CheckStore.class), List.of(new FakeExecutor(CheckType.HTTP)));

        // when
        // then
        assertThatThrownBy(() -> schedule.executorFor(CheckType.TCP))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TCP");
    }

    private record FakeExecutor(CheckType type) implements CheckExecutor {

        @Override
        public CheckResult execute(Check check) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CheckFormDescriptor formDescriptor() {
            return new CheckFormDescriptor(type, List.of());
        }
    }
}
