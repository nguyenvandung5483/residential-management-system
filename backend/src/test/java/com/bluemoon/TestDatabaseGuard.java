package com.bluemoon;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Profiles;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Reject a non-test schema before Flyway or application beans can write to it. */
public class TestDatabaseGuard implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        if (!context.getEnvironment().acceptsProfiles(Profiles.of("test"))) {
            throw new IllegalStateException("Database integration tests require the test profile");
        }
        String configuredUrl = context.getEnvironment().getRequiredProperty("TEST_DB_URL");
        String url = context.getEnvironment().getRequiredProperty("spring.datasource.url");
        if (!url.equals(configuredUrl)) {
            throw new IllegalStateException("Test datasource must use TEST_DB_URL");
        }
        validateTestUrl(url, context.getEnvironment().getRequiredProperty("DB_URL"));
        String flywayUrl = context.getEnvironment().getProperty("spring.flyway.url");
        if (flywayUrl != null && !flywayUrl.equals(url)) {
            throw new IllegalStateException("Test Flyway must use the same datasource as TEST_DB_URL");
        }
    }

    /** Pure validation: called before either Spring initialization or direct JDBC access. */
    public static void validateTestUrl(String testUrl, String applicationUrl) {
        String testSchema = schema(testUrl);
        String applicationSchema = schema(applicationUrl);
        if (!testSchema.endsWith("_test")) {
            throw new IllegalStateException("Test database schema name must end in _test");
        }
        // Conservative across hosts and case: aliases/Windows casing must not bypass separation.
        if (testSchema.equalsIgnoreCase(applicationSchema)) {
            throw new IllegalStateException("Test database schema must differ from DB_URL");
        }
    }

    private static String schema(String jdbcUrl) {
        try {
            if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:mysql://")) throw new IllegalArgumentException();
            var uri = URI.create(jdbcUrl.substring("jdbc:".length()));
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null
                    || uri.getRawPath() == null || !uri.getRawPath().matches("/[A-Za-z0-9_]+")) {
                throw new IllegalArgumentException();
            }
            if (uri.getRawQuery() != null) {
                for (String parameter : uri.getRawQuery().split("&")) {
                    String key = URLDecoder.decode(parameter.split("=", 2)[0], StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                    if (java.util.Set.of("database", "databasename", "dbname", "schema", "catalog").contains(key)) {
                        throw new IllegalArgumentException();
                    }
                }
            }
            return uri.getRawPath().substring(1);
        } catch (IllegalArgumentException error) {
            // Deliberately omit the input URL; it can contain credentials.
            throw new IllegalStateException("Database guard requires a single-host jdbc:mysql URL with an explicit schema and no schema override");
        }
    }
}
