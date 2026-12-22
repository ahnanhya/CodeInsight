package com.codelens.backend.dto;

import java.time.LocalDateTime;

public record AccountResponse(Long id, String username, String email, String githubUsername, LocalDateTime createdAt) {}
