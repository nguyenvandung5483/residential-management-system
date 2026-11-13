package com.bluemoon;

import com.bluemoon.config.DevDataInitializer;
import com.bluemoon.config.DevOverviewController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class NonDevIsolationTest {
    @Autowired ApplicationContext context;

    @Test
    void devSeedAndSampleEndpointDoNotExistOutsideDevProfile() {
        assertThat(context.getBeansOfType(DevDataInitializer.class)).isEmpty();
        assertThat(context.getBeansOfType(DevOverviewController.class)).isEmpty();
    }
}
