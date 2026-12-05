package com.bluemoon.config;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/integration-settings")
public class IntegrationSettingsController {
    private final IntegrationSettings settings;
    public IntegrationSettingsController(IntegrationSettings settings) { this.settings = settings; }
    @GetMapping public Map<String, Object> get() { return settings.view(); }
    @PutMapping public Map<String, Object> update(@RequestBody Map<String, Object> request) {
        return settings.update(request);
    }
}
