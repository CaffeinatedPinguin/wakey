package dev.wakey.leadership;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LeadershipProperties.class)
class LeadershipConfiguration {

    @Bean
    LeaderLease leaderLease(JdbcClient jdbc, LeadershipProperties properties) {
        return new JdbcLeaderLease(jdbc, properties.holderId(), properties.ttl());
    }

    @Bean
    TaskExecutor leaderLoopExecutor() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("leader-loop-");
        executor.setVirtualThreads(true);
        return executor;
    }

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService checkExecutor() {
        ThreadFactory factory = Thread.ofVirtual().name("check-", 0).factory();
        return Executors.newThreadPerTaskExecutor(factory);
    }
}
