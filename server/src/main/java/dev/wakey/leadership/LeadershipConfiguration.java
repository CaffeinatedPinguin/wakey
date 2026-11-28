package dev.wakey.leadership;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.task.SimpleAsyncTaskSchedulerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LeadershipProperties.class)
class LeadershipConfiguration {

    @Bean
    LeaderLease leaderLease(JdbcClient jdbc, LeadershipProperties properties) {
        return new JdbcLeaderLease(jdbc, properties.holderId(), properties.ttl());
    }

    @Bean
    SimpleAsyncTaskScheduler leaderLoopScheduler(SimpleAsyncTaskSchedulerBuilder builder) {
        return builder.threadNamePrefix("leader-loop-").virtualThreads(true).build();
    }
}
