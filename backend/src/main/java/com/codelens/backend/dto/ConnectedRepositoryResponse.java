package com.codelens.backend.dto;

import java.time.LocalDateTime;

public record ConnectedRepositoryResponse(
    Long id,
    String owner,
    String repoName,
    String fullName,
    String htmlUrl,
    String description,
    String defaultBranch,
    String visibility,
    Integer stargazersCount,
    LocalDateTime connectedAt
) {}
