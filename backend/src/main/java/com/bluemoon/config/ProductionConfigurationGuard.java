package com.bluemoon.config;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Fails closed when a production profile is configured with local or simulated behavior. */
@Component
@Profile("prod")
public final class ProductionConfigurationGuard {
    public ProductionConfigurationGuard(Environment environment) {
        validate(environment);
    }

    public static void validate(Environment environment) {
        if (environment.acceptsProfiles(org.springframework.core.env.Profiles.of("dev"))) {
            throw new IllegalStateException("The prod profile cannot run together with dev.");
        }
        if (!environment.getProperty("server.servlet.session.cookie.secure", Boolean.class, false)) {
            throw new IllegalStateException("Production requires Secure session cookies over HTTPS.");
        }
        if (environment.getProperty("app.bootstrap.enabled", Boolean.class, false)) {
            throw new IllegalStateException("Development account seeding must be disabled in production.");
        }
        String qrMode = environment.getProperty("app.payment.qr.mode", "disabled");
        if (!"disabled".equalsIgnoreCase(qrMode)) {
            throw new IllegalStateException("Production QR payments must stay disabled until a real provider adapter is configured.");
        }
        String callbackSecret = environment.getProperty("app.payment.qr.callback-secret", "").strip();
        if (callbackSecret.length() < 32 || "bluemoon-mock-only".equals(callbackSecret)) {
            throw new IllegalStateException("Production requires a unique QR callback secret of at least 32 characters.");
        }
    }
}
