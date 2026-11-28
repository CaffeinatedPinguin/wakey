package dev.wakey.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import dev.wakey.testsupport.PostgresIntegrationTest;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import io.micrometer.core.instrument.search.Search;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

/** Runs the message queue contract against PostgreSQL and checks its Micrometer metrics. */
class PostgresMessageQueueTest extends PostgresIntegrationTest implements MessageQueueContract {

    private static final String PUBLISH_WAIT_TIMER = "wakey.queue.publish.wait";

    private static final String CONSUMER_LAG_GAUGE = "wakey.queue.consumer.lag";

    @Test
    void thePublishWaitIsTimed() {
        // given
        String topic = unique("publish-wait");

        // when
        publish(topic, "one", "payload-1");

        // then
        MeterRegistry registry = bean(MeterRegistry.class);
        Search search = registry.find(PUBLISH_WAIT_TIMER).tag("topic", topic);
        Timer timer = Objects.requireNonNull(search.timer());
        HistogramSnapshot snapshot = timer.takeSnapshot();
        assertThat(timer.count()).isEqualTo(1);
        assertThat(snapshot.percentileValues())
                .extracting(ValueAtPercentile::percentile)
                .containsExactly(0.99);
    }

    @Test
    void theConsumerLagFollowsTheCursor() {
        // given
        String topic = unique("lag");
        String consumer = unique("consumer");
        MeterRegistry registry = bean(MeterRegistry.class);
        queue().poll(consumer, topic, 10);
        double lagBeforePublish = consumerLag(registry, consumer, topic);

        // when
        publish(topic, "one", "payload-1");
        publish(topic, "two", "payload-2");
        publish(topic, "three", "payload-3");
        List<QueuedMessage> messages = queue().poll(consumer, topic, 10);
        double lagAfterPublish = consumerLag(registry, consumer, topic);
        QueuedMessage lastMessage = messages.get(2);
        queue().ack(consumer, topic, lastMessage.cursor());
        double lagAfterAck = consumerLag(registry, consumer, topic);

        // then
        assertThat(lagAfterPublish - lagBeforePublish).isEqualTo(3.0);
        assertThat(lagAfterAck).isZero();
    }

    @Test
    void anotherTopicDoesNotRaiseTheLag() {
        // given
        String topic = unique("lag-isolated");
        String otherTopic = unique("lag-other");
        String consumer = unique("consumer");
        MeterRegistry registry = bean(MeterRegistry.class);
        publish(topic, "one", "payload-1");
        publish(topic, "two", "payload-2");
        List<QueuedMessage> messages = queue().poll(consumer, topic, 10);
        long lastCursor = messages.get(1).cursor();
        queue().ack(consumer, topic, lastCursor);
        double lagBeforeOtherTopic = consumerLag(registry, consumer, topic);

        // when
        publish(otherTopic, "three", "payload-3");
        double lagAfterOtherTopic = consumerLag(registry, consumer, topic);

        // then
        assertThat(lagBeforeOtherTopic).isZero();
        assertThat(lagAfterOtherTopic).isZero();
    }

    private void publish(String topic, String key, String payload) {
        TransactionTemplate template = new TransactionTemplate(transactions());
        template.executeWithoutResult(status -> queue().publish(topic, key, payload));
    }

    private static double consumerLag(MeterRegistry registry, String consumer, String topic) {
        Search search =
                registry.find(CONSUMER_LAG_GAUGE).tag("consumer", consumer).tag("topic", topic);
        Gauge gauge = Objects.requireNonNull(search.gauge());
        return gauge.value();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }
}
