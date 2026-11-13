package com.bluemoon;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/** Reject a non-test schema before Flyway or application beans can write to it. */
public class TestDatabaseGuard implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        String configuredUrl = context.getEnvironment().getRequiredProperty("TEST_DB_URL");
        String url = context.getEnvironment().getRequiredProperty("spring.datasource.url");
        if (!url.equals(configuredUrl) || !url.matches("^jdbc:mysql://[^/]+/[A-Za-z0-9_]+_test(?:\\?.*)?$")) {
            throw new IllegalStateException("TEST_DB_URL must point to a separate MySQL schema ending in _test");
        }
    }
}
