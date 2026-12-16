package com.codelens.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class UpdateSettingsRequest {
    @NotBlank
    @Pattern(regexp = "light|dark", message = "Theme must be light or dark.")
    private String themePreference;
    private boolean emailNotificationsEnabled;
    private boolean reviewNotificationsEnabled;

    public String getThemePreference() { return themePreference; }
    public void setThemePreference(String themePreference) { this.themePreference = themePreference; }
    public boolean isEmailNotificationsEnabled() { return emailNotificationsEnabled; }
    public void setEmailNotificationsEnabled(boolean enabled) { this.emailNotificationsEnabled = enabled; }
    public boolean isReviewNotificationsEnabled() { return reviewNotificationsEnabled; }
    public void setReviewNotificationsEnabled(boolean enabled) { this.reviewNotificationsEnabled = enabled; }
}
