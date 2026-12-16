package com.codelens.backend.dto;

public record SettingsResponse(
    String themePreference,
    boolean emailNotificationsEnabled,
    boolean reviewNotificationsEnabled
) {}
