package com.codelens.backend.service;

import com.codelens.backend.dto.AccountResponse;
import com.codelens.backend.dto.ChangePasswordRequest;
import com.codelens.backend.dto.UpdateProfileRequest;
import com.codelens.backend.entity.User;
import com.codelens.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String email) {
        return toResponse(findUser(email));
    }

    @Transactional
    public AccountResponse updateProfile(String authenticatedEmail, UpdateProfileRequest request) {
        User user = findUser(authenticatedEmail);
        String newUsername = request.getUsername().trim();
        String newEmail = request.getEmail().trim().toLowerCase();

        userRepository.findByUsernameIgnoreCase(newUsername)
            .filter(existing -> !existing.getId().equals(user.getId()))
            .ifPresent(existing -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "That username is already in use."); });

        userRepository.findByEmailIgnoreCase(newEmail)
            .filter(existing -> !existing.getId().equals(user.getId()))
            .ifPresent(existing -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "That email address is already in use."); });

        user.setUsername(newUsername);
        user.setEmail(newEmail);
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = findUser(email);
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your current password is incorrect.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private AccountResponse toResponse(User user) {
        return new AccountResponse(user.getId(), user.getUsername(), user.getEmail(), user.getCreatedAt());
    }
}
