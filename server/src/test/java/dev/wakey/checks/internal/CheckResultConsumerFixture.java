package dev.wakey.checks.internal;

import dev.wakey.checks.internal.result.CheckResultConsumer;
import org.springframework.context.ApplicationContext;

/**
 * Test-only access to the package-private result consumer: the scheduler test moved to the executor
 * module still consumes its published results through the checks consumer.
 */
public final class CheckResultConsumerFixture {

    private final CheckResultConsumer consumer;

    private CheckResultConsumerFixture(CheckResultConsumer consumer) {
        this.consumer = consumer;
    }

    public static CheckResultConsumerFixture of(ApplicationContext context) {
        return new CheckResultConsumerFixture(context.getBean(CheckResultConsumer.class));
    }

    public int consumeBatch() {
        return consumer.consumeBatch();
    }
}
