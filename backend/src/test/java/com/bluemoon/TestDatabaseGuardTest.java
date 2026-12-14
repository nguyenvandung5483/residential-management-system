package com.bluemoon;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;

class TestDatabaseGuardTest {
    private static final String APP = "jdbc:mysql://127.0.0.1:3307/bluemoon?useSSL=false";
    private static final String TEST = "jdbc:mysql://127.0.0.1:3307/bluemoon_test?useSSL=false";

    @Test void acceptsSeparateTestSchemaWithStandardConnectionOptions() {
        assertThatCode(() -> TestDatabaseGuard.validateTestUrl(TEST, APP)).doesNotThrowAnyException();
        assertThatCode(() -> TestDatabaseGuard.validateTestUrl("jdbc:mysql://localhost/isolated_test", APP)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "jdbc:mysql://localhost/bluemoon", "jdbc:mysql://localhost/", "jdbc:mysql://localhost/a_test/other",
        "jdbc:mysql://localhost/a%5Ftest", "jdbc:mysql://localhost/a_test#fragment",
        "jdbc:mysql://user:secret@localhost/a_test", "jdbc:mysql://localhost/a_test?database=bluemoon",
        "jdbc:mysql://localhost/a_test?%73chema=bluemoon", "jdbc:mysql:loadbalance://localhost/a_test",
        "jdbc:h2:mem:a_test", "not-a-jdbc-url"
    })
    void rejectsInvalidOrAmbiguousTestTargets(String url) {
        assertThatIllegalStateException().isThrownBy(() -> TestDatabaseGuard.validateTestUrl(url, APP));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "jdbc:mysql://127.0.0.1:3307/bluemoon_test?useSSL=true",
        "jdbc:mysql://localhost:3307/bluemoon_test", "jdbc:mysql://another-host/BLUEMOON_test"
    })
    void rejectsApplicationSchemaEvenWithTestSuffixOrDifferentHostSpelling(String url) {
        assertThatIllegalStateException().isThrownBy(() -> TestDatabaseGuard.validateTestUrl(url, TEST));
    }

    @Test void rejectsMissingApplicationUrlAndDoesNotPrintCredentials() {
        assertThatIllegalStateException().isThrownBy(() -> TestDatabaseGuard.validateTestUrl(TEST, null));
        assertThatThrownBy(() -> TestDatabaseGuard.validateTestUrl("jdbc:mysql://user:secret@localhost/a_test", APP))
                .hasMessageNotContaining("secret").hasMessageNotContaining("user:");
    }

    private MockEnvironment validEnvironment() {
        var environment = new MockEnvironment().withProperty("DB_URL", APP)
                .withProperty("TEST_DB_URL", TEST).withProperty("spring.datasource.url", TEST);
        environment.setActiveProfiles("test");
        return environment;
    }

    private void initialize(MockEnvironment environment) {
        try (var context = new GenericApplicationContext()) {
            context.setEnvironment(environment);
            // Do not refresh: the guard must finish before a DataSource/Flyway can be created.
            new TestDatabaseGuard().initialize(context);
            assertThat(context.isActive()).isFalse();
        }
    }

    @Test void allowsCorrectSpringConfigurationBeforeContextRefresh() {
        assertThatCode(() -> initialize(validEnvironment())).doesNotThrowAnyException();
    }
    @Test void rejectsDatasourceOverrideBeforeContextRefresh() {
        assertThatIllegalStateException().isThrownBy(() -> initialize(validEnvironment().withProperty("spring.datasource.url", APP)));
    }
    @Test void rejectsFlywayOverrideBeforeContextRefresh() {
        assertThatIllegalStateException().isThrownBy(() -> initialize(validEnvironment().withProperty("spring.flyway.url", APP)));
    }
    @Test void permitsFlywayExplicitlyUsingTheSameTestDatasource() {
        assertThatCode(() -> initialize(validEnvironment().withProperty("spring.flyway.url", TEST))).doesNotThrowAnyException();
    }
    @Test void rejectsMissingTestProfileBeforeContextRefresh() {
        var environment = validEnvironment(); environment.setActiveProfiles("dev");
        assertThatIllegalStateException().isThrownBy(() -> initialize(environment));
    }
    @Test void rejectsSameSchemaForMigrationAndIntegrationTests() {
        assertThatIllegalStateException().isThrownBy(() -> TestDatabaseGuard.validateTestUrl(TEST, TEST));
    }
}
