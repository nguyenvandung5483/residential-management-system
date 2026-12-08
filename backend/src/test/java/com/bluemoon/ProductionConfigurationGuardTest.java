package com.bluemoon;

import com.bluemoon.config.ProductionConfigurationGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionConfigurationGuardTest {
    private MockEnvironment validProduction() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        return environment
                .withProperty("server.servlet.session.cookie.secure", "true")
                .withProperty("app.bootstrap.enabled", "false")
                .withProperty("app.payment.qr.mode", "disabled")
                .withProperty("app.payment.qr.callback-secret", "production-only-random-secret-long-enough");
    }

    @Test void acceptsSecureProductionConfigurationWithMockQrDisabled() {
        assertThatCode(() -> ProductionConfigurationGuard.validate(validProduction())).doesNotThrowAnyException();
    }

    @Test void rejectsInsecureCookiesDevelopmentSeedMockQrAndDevProfile() {
        assertThatThrownBy(() -> ProductionConfigurationGuard.validate(validProduction()
                .withProperty("server.servlet.session.cookie.secure", "false")))
                .hasMessageContaining("Secure session cookies");
        assertThatThrownBy(() -> ProductionConfigurationGuard.validate(validProduction()
                .withProperty("app.bootstrap.enabled", "true")))
                .hasMessageContaining("seeding must be disabled");
        assertThatThrownBy(() -> ProductionConfigurationGuard.validate(validProduction()
                .withProperty("app.payment.qr.mode", "mock")))
                .hasMessageContaining("QR payments must stay disabled");
        MockEnvironment devAndProd = validProduction();
        devAndProd.setActiveProfiles("dev", "prod");
        assertThatThrownBy(() -> ProductionConfigurationGuard.validate(devAndProd))
                .hasMessageContaining("cannot run together with dev");
    }

    @Test void rejectsMissingOrWeakCallbackSecret() {
        assertThatThrownBy(() -> ProductionConfigurationGuard.validate(validProduction()
                .withProperty("app.payment.qr.callback-secret", "bluemoon-mock-only")))
                .hasMessageContaining("unique QR callback secret");
        assertThatThrownBy(() -> ProductionConfigurationGuard.validate(validProduction()
                .withProperty("app.payment.qr.callback-secret", "short")))
                .hasMessageContaining("unique QR callback secret");
    }
}
