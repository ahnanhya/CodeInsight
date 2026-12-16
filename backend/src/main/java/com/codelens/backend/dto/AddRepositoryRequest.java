package com.codelens.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class AddRepositoryRequest {

    @NotBlank(message = "GitHub owner is required.")
    @Size(max = 100, message = "GitHub owner must be 100 characters or fewer.")
    @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "GitHub owner contains invalid characters.")
    private String owner;

    @NotBlank(message = "Repository name is required.")
    @Size(max = 100, message = "Repository name must be 100 characters or fewer.")
    @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "Repository name contains invalid characters.")
    private String repoName;

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getRepoName() { return repoName; }
    public void setRepoName(String repoName) { this.repoName = repoName; }
}
