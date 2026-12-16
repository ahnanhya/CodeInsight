package com.codelens.backend.service;

import com.codelens.backend.dto.SettingsResponse;
import com.codelens.backend.dto.UpdateSettingsRequest;
import com.codelens.backend.entity.User;
import com.codelens.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SettingsService {
    private final UserRepository userRepository;

    public SettingsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public SettingsResponse getSettings(String email) {
        return toResponse(findUser(email));
    }

    @Transactional
    public SettingsResponse updateSettings(String email, UpdateSettingsRequest request) {
        User user = findUser(email);
        user.setThemePreference(request.getThemePreference());
        user.setEmailNotificationsEnabled(request.isEmailNotificationsEnabled());
        user.setReviewNotificationsEnabled(request.isReviewNotificationsEnabled());
        return toResponse(userRepository.save(user));
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private SettingsResponse toResponse(User user) {
        return new SettingsResponse(
            user.getThemePreference(),
            user.isEmailNotificationsEnabled(),
            user.isReviewNotificationsEnabled()
        );
    }
}
