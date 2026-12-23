package com.codelens.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.codelens.backend.entity.GitCommitActivity;
import com.codelens.backend.repository.GitCommitActivityRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

class GitActivityServiceTest {

    @Test
    void recordsAnalysisFailureReasonWithoutRejectingCommit() {
        GitCommitActivityRepository repository =
                mock(GitCommitActivityRepository.class);
        GitHubService github = mock(GitHubService.class);
        JavaCodeAnalyzer analyzer = mock(JavaCodeAnalyzer.class);
        String sha = "0123456789012345678901234567890123456789";

        when(repository.findFirstByRepositoryNameIgnoreCaseAndBranchNameOrderByPushedAtDescIdDesc(
                "example/project",
                "main"))
                .thenReturn(Optional.empty());
        when(repository.findByCommitSha(sha)).thenReturn(Optional.empty());
        when(github.getCommitDetails("example", "project", sha))
                .thenReturn(Map.of());
        when(github.getFileContent(
                "example",
                "project",
                "src/Main.java",
                sha))
                .thenThrow(new IllegalStateException(
                        "GitHub did not return file content"));
        when(repository.save(any(GitCommitActivity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GitActivityService service = new GitActivityService(
                repository,
                github,
                analyzer,
                new ObjectMapper(),
                "");
        service.acceptPush(Map.of(
                "repository", Map.of("full_name", "example/project"),
                "ref", "refs/heads/main",
                "sender", Map.of("login", "developer"),
                "commits", List.of(Map.of(
                        "id", sha,
                        "message", "Update source",
                        "timestamp", "2026-12-21T12:00:00Z",
                        "author", Map.of(
                                "name", "Developer",
                                "email", "developer@example.com"),
                        "modified", List.of("src/Main.java")))));

        ArgumentCaptor<GitCommitActivity> saved =
                ArgumentCaptor.forClass(GitCommitActivity.class);
        verify(repository).save(saved.capture());

        assertThat(saved.getValue().getAnalysisStatus()).isEqualTo("FAILED");
        assertThat(saved.getValue().getAnalysisError())
                .isEqualTo("GitHub did not return file content");
        assertThat(saved.getValue().getCommitSha()).isEqualTo(sha);
    }
}
