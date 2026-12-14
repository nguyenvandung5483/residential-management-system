package com.bluemoon.config;

import com.bluemoon.common.exception.BusinessException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;

/** Runtime integration configuration; encrypted on disk, never returned with secrets. */
@Service
public class IntegrationSettings {
    private static final Map<String, String> PROPERTIES = Map.ofEntries(
        Map.entry("bankId", "bluemoon.payment.vietqr.bank-id"),
        Map.entry("accountNo", "bluemoon.payment.vietqr.account-no"),
        Map.entry("accountName", "bluemoon.payment.vietqr.account-name"),
        Map.entry("template", "bluemoon.payment.vietqr.template"),
        Map.entry("sepayApiToken", "bluemoon.payment.sepay-api-token"),
        Map.entry("webhookSecret", "bluemoon.payment.webhook-secret"),
        Map.entry("mailEnabled", "bluemoon.mail.enabled"),
        Map.entry("mailUsername", "spring.mail.username"),
        Map.entry("mailPassword", "spring.mail.password"),
        Map.entry("mailFromName", "bluemoon.mail.from-name"));
    private static final Set<String> SECRETS = Set.of("sepayApiToken", "webhookSecret", "mailPassword");
    private final Environment environment;
    private final ObjectMapper mapper;
    private final Path directory;
    private Map<String, String> saved = Map.of();

    public IntegrationSettings(Environment environment, ObjectMapper mapper,
            @Value("${bluemoon.integrations.directory:.local/integrations}") String directory) {
        this.environment = environment;
        this.mapper = mapper;
        this.directory = Path.of(directory);
        Path file = this.directory.resolve("settings.enc");
        if (Files.exists(file)) {
            try {
                byte[] data = Files.readAllBytes(file);
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, Arrays.copyOf(data, 12)));
                saved = Map.copyOf(mapper.readValue(cipher.doFinal(Arrays.copyOfRange(data, 12, data.length)),
                        new TypeReference<Map<String, String>>() {}));
            } catch (Exception exception) {
                throw new IllegalStateException("Cannot read integration settings; restore settings.enc and settings.key together", exception);
            }
        }
    }

    public synchronized String value(String name) {
        return saved.getOrDefault(name, environment.getProperty(PROPERTIES.get(name), ""));
    }

    public synchronized Map<String, Object> view() {
        Map<String, Object> result = new LinkedHashMap<>();
        for (String name : PROPERTIES.keySet()) {
            if (SECRETS.contains(name)) result.put(name + "Configured", !value(name).isBlank());
            else if (name.equals("mailEnabled")) result.put(name, Boolean.parseBoolean(value(name)));
            else result.put(name, value(name));
        }
        return result;
    }

    public synchronized Map<String, Object> update(Map<String, Object> request) {
        Map<String, String> next = new HashMap<>();
        PROPERTIES.keySet().forEach(name -> next.put(name, value(name)));
        for (var entry : request.entrySet()) {
            String name = entry.getKey();
            if (!PROPERTIES.containsKey(name)) throw invalid("Trường cấu hình không hợp lệ: " + name);
            Object raw = entry.getValue();
            if (!(raw instanceof String) && !(name.equals("mailEnabled") && raw instanceof Boolean))
                throw invalid("Giá trị cấu hình không hợp lệ: " + name);
            String value = raw.toString().trim();
            if (value.length() > 2048) throw invalid("Giá trị cấu hình quá dài: " + name);
            // Blank secret fields preserve the current secret; JSON null explicitly clears it is unsupported.
            if (SECRETS.contains(name) && value.isEmpty()) continue;
            next.put(name, value);
        }
        if (!Set.of("true", "false").contains(next.get("mailEnabled"))) throw invalid("Trạng thái gửi mail không hợp lệ");
        if (!next.get("bankId").matches("[A-Za-z0-9]{2,20}")
                || !next.get("accountNo").matches("[0-9]{6,30}")
                || next.get("accountName").isBlank()
                || !Set.of("compact", "compact2", "qr_only", "print").contains(next.get("template")))
            throw invalid("Kiểm tra mã ngân hàng, số tài khoản, tên chủ tài khoản và mẫu VietQR");
        if (!next.get("webhookSecret").isEmpty() && next.get("webhookSecret").length() < 32)
            throw invalid("Secret webhook cần ít nhất 32 ký tự");
        if (Boolean.parseBoolean(next.get("mailEnabled")) &&
                (!next.get("mailUsername").matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || next.get("mailPassword").isBlank()))
            throw invalid("Nhập địa chỉ Gmail và mật khẩu ứng dụng trước khi bật gửi thông báo");
        if (next.get("mailFromName").contains("\r") || next.get("mailFromName").contains("\n"))
            throw invalid("Tên người gửi không hợp lệ");
        try {
            Files.createDirectories(directory);
            byte[] nonce = new byte[12];
            new SecureRandom().nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(true), new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(mapper.writeValueAsBytes(next));
            byte[] data = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, data, 0, nonce.length);
            System.arraycopy(encrypted, 0, data, nonce.length, encrypted.length);
            Path temp = Files.createTempFile(directory, "settings-", ".tmp");
            try {
                Files.write(temp, data);
                Files.move(temp, directory.resolve("settings.enc"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp); }
            saved = Map.copyOf(next);
            return view();
        } catch (Exception exception) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "SETTINGS_SAVE_FAILED",
                    "Không lưu được cấu hình. Kiểm tra thư mục cấu hình của máy chủ.", Map.of());
        }
    }

    public synchronized JavaMailSenderImpl mailSender() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("smtp.gmail.com");
        sender.setPort(587);
        sender.setUsername(value("mailUsername"));
        sender.setPassword(value("mailPassword").replace(" ", ""));
        sender.setDefaultEncoding("UTF-8");
        Properties properties = sender.getJavaMailProperties();
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.starttls.enable", "true");
        properties.setProperty("mail.smtp.starttls.required", "true");
        properties.setProperty("mail.smtp.connectiontimeout", "5000");
        properties.setProperty("mail.smtp.timeout", "10000");
        properties.setProperty("mail.smtp.writetimeout", "10000");
        return sender;
    }

    private SecretKeySpec key(boolean create) throws Exception {
        Path file = directory.resolve("settings.key");
        if (create && !Files.exists(file)) {
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            Files.write(file, bytes, StandardOpenOption.CREATE_NEW);
        }
        return new SecretKeySpec(Files.readAllBytes(file), "AES");
    }

    private BusinessException invalid(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_INTEGRATION_SETTINGS", message, Map.of());
    }
}
