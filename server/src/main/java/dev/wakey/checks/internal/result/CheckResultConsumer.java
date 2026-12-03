package dev.wakey.checks.internal.result;

import dev.wakey.checks.execution.CheckResultMessage;
import dev.wakey.checks.execution.CheckResults;
import dev.wakey.messaging.MessageQueue;
import dev.wakey.messaging.QueuedMessage;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Consumes check results: poll, store and acknowledge a batch in one transaction. */
@Slf4j
@Component
@EnableConfigurationProperties(CheckResultConsumerProperties.class)
@RequiredArgsConstructor
public class CheckResultConsumer {

    static final String CONSUMER = "check-results";

    private final MessageQueue queue;

    private final CheckResults results;

    private final ObjectMapper objectMapper;

    private final CheckResultConsumerProperties properties;

    @Transactional
    public int consumeBatch() {
        List<QueuedMessage> messages = queue.poll(CONSUMER, CheckResultMessage.TOPIC, properties.batchSize());
        int stored = 0;
        for (QueuedMessage message : messages) {
            stored += process(message);
        }
        if (!messages.isEmpty()) {
            QueuedMessage last = messages.getLast();
            queue.ack(CONSUMER, CheckResultMessage.TOPIC, last.cursor());
        }
        if (stored > 0) {
            log.debug("Consumed {} of {} check result messages", stored, messages.size());
        }
        return stored;
    }

    private int process(QueuedMessage message) {
        CheckResultMessage decoded = decode(message);
        int stored = 0;
        if (decoded != null && decoded.version() != CheckResultMessage.VERSION) {
            log.error(
                    "Skipping a check result message with unknown version {} at cursor {}",
                    decoded.version(),
                    message.cursor());
        } else if (decoded != null) {
            stored = store(decoded, message);
        }
        return stored;
    }

    private int store(CheckResultMessage decoded, QueuedMessage message) {
        int stored = 0;
        try {
            stored = results.recordFromMessage(decoded) ? 1 : 0;
        } catch (DuplicateKeyException exception) {
            log.debug("Skipping a duplicate check result at cursor {}", message.cursor(), exception);
        } catch (DataIntegrityViolationException exception) {
            log.warn("Skipping an unprocessable check result at cursor {}", message.cursor(), exception);
        }
        return stored;
    }

    @Nullable
    private CheckResultMessage decode(QueuedMessage message) {
        try {
            return objectMapper.readValue(message.payload(), CheckResultMessage.class);
        } catch (JacksonException exception) {
            String type = classify(exception);
            log.warn("Skipping an unreadable check result message at cursor {} ({})", message.cursor(), type);
            return null;
        }
    }

    private static String classify(JacksonException exception) {
        return exception.getClass().getSimpleName();
    }
}
