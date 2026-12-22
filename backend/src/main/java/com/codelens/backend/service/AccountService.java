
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

    public AccountService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String email) {
        User user = findUser(email);
        return toResponse(user);
    }

    @Transactional
    public AccountResponse updateProfile(
            String authenticatedEmail,
            UpdateProfileRequest request) {

        User user = findUser(authenticatedEmail);

        if (request.getUsername() == null
                || request.getUsername().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Username cannot be empty."
            );
        }

        if (request.getEmail() == null
                || request.getEmail().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email cannot be empty."
            );
        }

        String newUsername = request.getUsername().trim();
        String newEmail = request.getEmail().trim().toLowerCase();

        // Check whether the username is already used by another account.
        userRepository.findByUsernameIgnoreCase(newUsername)
                .filter(existing ->
                        !existing.getId().equals(user.getId()))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "That username is already in use."
                    );
                });

        // Check whether the email is already used by another account.
        userRepository.findByEmailIgnoreCase(newEmail)
                .filter(existing ->
                        !existing.getId().equals(user.getId()))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "That email address is already in use."
                    );
                });

        // Update GitHub username.
        String githubUsername = request.getGithubUsername();

        if (githubUsername != null) {
            githubUsername = githubUsername.trim();
        }

        user.setGithubUsername(
                githubUsername == null || githubUsername.isBlank()
                        ? null
                        : githubUsername
        );

        user.setUsername(newUsername);
        user.setEmail(newEmail);

        User updatedUser = userRepository.save(user);

        return toResponse(updatedUser);
    }

    @Transactional
    public void changePassword(
            String email,
            ChangePasswordRequest request) {

        User user = findUser(email);

        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(
                        request.getCurrentPassword(),
                        user.getPasswordHash())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your current password is incorrect."
            );
        }

        user.setPasswordHash(
                passwordEncoder.encode(request.getNewPassword())
        );

        userRepository.save(user);
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Account not found."
                ));
    }

    private AccountResponse toResponse(User user) {
        return new AccountResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getGithubUsername(),
                user.getCreatedAt()
        );
    }
}
