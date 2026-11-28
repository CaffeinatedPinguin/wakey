package dev.wakey.messaging;

import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The queue timings from {@code wakey.queue.*}. */
@Validated
@ConfigurationProperties(prefix = "wakey.queue")
public record QueueProperties(@DurationMin(millis = 1) Duration slowPublishWait) {}
