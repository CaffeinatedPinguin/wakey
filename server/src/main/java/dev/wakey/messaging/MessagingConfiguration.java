package dev.wakey.messaging;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    MessageQueue messageQueue(JdbcClient jdbc, MeterRegistry meterRegistry) {
        return new JdbcMessageQueue(jdbc, meterRegistry);
    }
}
