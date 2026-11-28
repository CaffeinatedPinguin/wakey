package dev.wakey.testsupport;

import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Replaces the test data source with a wrapper that counts the statements a test runs. */
@TestConfiguration(proxyBeanMethods = false)
public class QueryCountingConfiguration {

    @Bean
    static BeanPostProcessor queryCountingDataSourcePostProcessor() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof DataSource dataSource && !(bean instanceof QueryCountingDataSource)) {
                    return new QueryCountingDataSource(dataSource);
                }
                return bean;
            }
        };
    }
}
