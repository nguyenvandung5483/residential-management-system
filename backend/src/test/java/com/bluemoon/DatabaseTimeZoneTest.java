package com.bluemoon;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class DatabaseTimeZoneTest {
    @Test void databaseDefaultsAndJdbcReadTheSameInstant() throws Exception {
        TestDatabaseGuard.validateTestUrl(System.getenv("TEST_DB_URL"), System.getenv("DB_URL"));
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        var properties = yaml.getObject();
        var config = new HikariConfig();
        config.setJdbcUrl(System.getenv("TEST_DB_URL"));
        config.setUsername(System.getenv("TEST_DB_USERNAME"));
        config.setPassword(System.getenv("TEST_DB_PASSWORD"));
        config.setMaximumPoolSize(1);
        config.setConnectionInitSql(properties.getProperty("spring.datasource.hikari.connection-init-sql"));
        config.addDataSourceProperty("connectionTimeZone", properties.getProperty("spring.datasource.hikari.data-source-properties.connectionTimeZone"));
        try (var pool = new HikariDataSource(config); var connection = pool.getConnection(); var sql = connection.createStatement()) {
            try (var row = sql.executeQuery("SELECT @@session.time_zone")) {
                row.next();
                assertThat(row.getString(1)).isEqualTo("+00:00");
            }
            sql.execute("CREATE TEMPORARY TABLE timezone_probe (recorded_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6))");
            var before = Instant.now();
            sql.executeUpdate("INSERT INTO timezone_probe () VALUES ()");
            try (var row = sql.executeQuery("SELECT recorded_at FROM timezone_probe")) {
                row.next();
                var recorded = row.getTimestamp(1).toInstant();
                assertThat(Duration.between(before, recorded).abs()).isLessThan(Duration.ofSeconds(5));
            }
        }
    }
}
