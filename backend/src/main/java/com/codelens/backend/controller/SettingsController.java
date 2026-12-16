package com.codelens.backend.controller;

import com.codelens.backend.dto.SettingsResponse;
import com.codelens.backend.dto.UpdateSettingsRequest;
import com.codelens.backend.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping("/me")
    public SettingsResponse getMySettings(org.springframework.security.core.Authentication authentication) {
        return settingsService.getSettings(authentication.getName());
    }

    @PutMapping("/me")
    public SettingsResponse updateMySettings(
        org.springframework.security.core.Authentication authentication,
        @Valid @RequestBody UpdateSettingsRequest request
    ) {
        return settingsService.updateSettings(authentication.getName(), request);
    }
}
