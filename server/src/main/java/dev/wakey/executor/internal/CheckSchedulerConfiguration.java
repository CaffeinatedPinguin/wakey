package dev.wakey.executor.internal;

import java.util.concurrent.Semaphore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;

/** Binds the scheduler switches and creates the bounded virtual-thread task runner. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CheckSchedulerProperties.class)
class CheckSchedulerConfiguration {

    @Bean
    SimpleAsyncTaskExecutor checkExecutor(CheckSchedulerProperties properties) {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("check-");
        executor.setVirtualThreads(true);
        long terminationTimeoutMillis = properties.taskTerminationTimeout().toMillis();
        executor.setTaskTerminationTimeout(terminationTimeoutMillis);
        return executor;
    }

    @Bean
    Semaphore checkPermits(CheckSchedulerProperties properties) {
        return new Semaphore(properties.parallelism());
    }
}
