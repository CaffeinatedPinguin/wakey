package dev.wakey.messaging;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(QueueProperties.class)
class MessagingConfiguration {

    @Bean
    MessageQueue messageQueue(JdbcClient jdbc, MeterRegistry meterRegistry, QueueProperties properties) {
        return new JdbcMessageQueue(jdbc, meterRegistry, properties);
    }
}
