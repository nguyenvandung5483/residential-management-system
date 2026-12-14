package com.bluemoon;

import com.bluemoon.config.IntegrationSettings;
import com.bluemoon.common.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;

class IntegrationSettingsTest {
    @TempDir Path directory;
    private final MockEnvironment environment = new MockEnvironment()
            .withProperty("bluemoon.payment.vietqr.bank-id", "MB")
            .withProperty("bluemoon.payment.vietqr.account-no", "123456789")
            .withProperty("bluemoon.payment.vietqr.account-name", "BLUEMOON")
            .withProperty("bluemoon.payment.vietqr.template", "compact2")
            .withProperty("bluemoon.mail.enabled", "false");

    private IntegrationSettings settings() {
        return new IntegrationSettings(environment, new ObjectMapper(), directory.toString());
    }

    @Test void persistsEncryptedSecretsAndNeverReturnsThem() throws Exception {
        var settings = settings();
        var response = settings.update(Map.of("sepayApiToken", "private-token", "mailPassword", "private-password"));
        assertThat(response).containsEntry("sepayApiTokenConfigured", true).doesNotContainKeys("sepayApiToken", "mailPassword");
        assertThat(new String(Files.readAllBytes(directory.resolve("settings.enc")), java.nio.charset.StandardCharsets.ISO_8859_1))
                .doesNotContain("private-token", "private-password");
        var restarted = settings();
        assertThat(restarted.value("sepayApiToken")).isEqualTo("private-token");
        restarted.update(Map.of("sepayApiToken", "", "mailPassword", "", "accountNo", "987654321"));
        assertThat(settings().value("sepayApiToken")).isEqualTo("private-token");
        assertThat(settings().value("accountNo")).isEqualTo("987654321");
    }

    @Test void invalidSettingsDoNotReplaceSavedConfiguration() {
        var settings = settings();
        assertThatThrownBy(() -> settings.update(Map.of("mailEnabled", true))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> settings.update(Map.of("accountNo", "../invalid"))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> settings.update(Map.of("webhookSecret", "short"))).isInstanceOf(BusinessException.class);
        assertThat(settings.value("mailEnabled")).isEqualTo("false");
        assertThat(directory.resolve("settings.enc")).doesNotExist();
    }

    @Test void gmailSenderUsesNewCredentialsImmediately() {
        var settings = settings();
        settings.update(Map.of("mailEnabled", true, "mailUsername", "admin@gmail.com", "mailPassword", "abcd efgh ijkl mnop"));
        assertThat(settings.mailSender().getUsername()).isEqualTo("admin@gmail.com");
        assertThat(settings.mailSender().getPassword()).isEqualTo("abcdefghijklmnop");
        settings.update(Map.of("mailUsername", "other@gmail.com", "mailPassword", "replacement-password"));
        assertThat(settings.mailSender().getUsername()).isEqualTo("other@gmail.com");
        assertThat(settings.mailSender().getHost()).isEqualTo("smtp.gmail.com");
    }

    @Test void qrUsesNewBankAccountWithoutRestart() {
        var settings = settings();
        var qr = new com.bluemoon.modules.billing.service.VietQrService();
        org.springframework.test.util.ReflectionTestUtils.setField(qr, "settings", settings);
        assertThat(qr.buildQrImageUrl(100000, "BM1H1")).contains("MB-123456789-compact2.png");
        settings.update(Map.of("bankId", "VCB", "accountNo", "987654321"));
        assertThat(qr.buildQrImageUrl(100000, "BM1H1")).contains("VCB-987654321-compact2.png");
    }
}
