package dev.wakey.checks.internal.result;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The result-consumer batch from {@code wakey.checks.consumer.batch-size}. */
@Validated
@ConfigurationProperties(prefix = "wakey.checks.consumer")
record CheckResultConsumerProperties(@Positive int batchSize) {}
