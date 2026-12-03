package dev.wakey.checks.internal;

import dev.wakey.checks.CheckType;
import dev.wakey.checks.internal.result.CheckResultStore;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationContext;

/**
 * Test-only store scoped to one space: the shared database holds checks of the other tests, so a
 * scheduler test sees only the checks of its own space. The production scheduler has no space scope.
 */
public final class CheckStoreFixture {

    private CheckStoreFixture() {}

    public static CheckStore scopedTo(ApplicationContext context, UUID spaceId) {
        CheckRepository repository = context.getBean(CheckRepository.class);
        CheckQueries queries = context.getBean(CheckQueries.class);
        CheckDueQueries dueQueries = context.getBean(CheckDueQueries.class);
        CheckResultStore resultStore = context.getBean(CheckResultStore.class);
        Clock clock = context.getBean(Clock.class);
        return new CheckStore(
                repository, queries, dueQueries, resultStore, clock, new CheckStore.DueLimitProperties(500)) {
            @Override
            public List<CheckEntity> due(Instant now, Set<CheckType> types) {
                return super.due(now, types).stream()
                        .filter(entity -> entity.spaceId().equals(spaceId))
                        .toList();
            }
        };
    }
}
