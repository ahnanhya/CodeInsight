package com.codelens.backend.service;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.repository.CodeReviewRepository;
import com.codelens.backend.repository.ConnectedRepositoryRepository;

@Component
public class RepositoryCodeFindingMonitor {

    private final ConnectedRepositoryRepository connectedRepositoryRepository;
    private final CodeReviewRepository codeReviewRepository;
    private final GitHubService gitHubService;
    private final RepositoryAnalysisService repositoryAnalysisService;

    public RepositoryCodeFindingMonitor(
            ConnectedRepositoryRepository connectedRepositoryRepository,
            CodeReviewRepository codeReviewRepository,
            GitHubService gitHubService,
            RepositoryAnalysisService repositoryAnalysisService) {

        this.connectedRepositoryRepository = connectedRepositoryRepository;
        this.codeReviewRepository = codeReviewRepository;
        this.gitHubService = gitHubService;
        this.repositoryAnalysisService = repositoryAnalysisService;
    }

    @Scheduled(
        fixedDelayString = "${codelens.code-finding-monitor.interval-ms:60000}",
        initialDelayString = "${codelens.code-finding-monitor.initial-delay-ms:15000}"
    )
    public void monitorConnectedRepositories() {

        List<ConnectedRepository> repositories =
                connectedRepositoryRepository.findAll();

        for (ConnectedRepository repository : repositories) {

            if (!repository.isMonitoringEnabled()) {
                continue;
            }

            try {
                analyseIfChanged(repository);
            } catch (Exception error) {
                System.err.println(
                    "Automatic code finding failed for "
                    + repository.getFullName()
                    + ": "
                    + error.getMessage()
                );
            }
        }
    }

    private void analyseIfChanged(ConnectedRepository repository)
            throws IOException {

        String branch = repository.getDefaultBranch();

        if (branch == null || branch.isBlank()) {
            System.err.println(
                "Skipping " + repository.getFullName()
                + ": no default branch is configured."
            );
            return;
        }

        String latestCommitSha = gitHubService.getLatestCommitSha(
            repository.getOwner(),
            repository.getRepoName(),
            branch
        );

        if (latestCommitSha == null || latestCommitSha.isBlank()) {
            return;
        }

        Optional<CodeReview> latestReview =
            codeReviewRepository
                .findFirstByRepositoryNameIgnoreCaseAndPullRequestNumberIsNullAndStatusIgnoreCaseOrderByCreatedAtDescIdDesc(
                    repository.getFullName(),
                    "COMPLETED"
                );

        // No PR number is used for these repository-wide reviews.
        if (latestReview.isPresent()
                && latestCommitSha.equals(latestReview.get().getHeadSha())) {
            return;
        }

        System.out.println(
            "Starting automatic code finding for "
            + repository.getFullName()
            + " on branch " + branch
        );

        repositoryAnalysisService.analyze(
            repository,
            branch,
            latestCommitSha
        );

        System.out.println(
            "Automatic code finding completed for "
            + repository.getFullName()
        );
    }
}