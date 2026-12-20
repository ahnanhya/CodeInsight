package com.codelens.backend.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.repository.CodeReviewRepository;
import com.codelens.backend.repository.ConnectedRepositoryRepository;

@Component
public class GitHubPullRequestMonitor {

    private final ConnectedRepositoryRepository connectedRepositoryRepository;
    private final CodeReviewRepository codeReviewRepository;
    private final PullRequestAnalysisService analysisService;

    public GitHubPullRequestMonitor(
            ConnectedRepositoryRepository connectedRepositoryRepository,
            CodeReviewRepository codeReviewRepository,
            PullRequestAnalysisService analysisService) {
        this.connectedRepositoryRepository = connectedRepositoryRepository;
        this.codeReviewRepository = codeReviewRepository;
        this.analysisService = analysisService;
    }

    // Poll connected repositories every minute while the backend is running.
    @Scheduled(fixedDelayString = "${codelens.monitor.interval-ms:60000}",
               initialDelayString = "${codelens.monitor.initial-delay-ms:15000}")
    public void monitorPullRequests() {
        List<ConnectedRepository> repositories = connectedRepositoryRepository.findAll();

        for (ConnectedRepository repository : repositories) {
            try {
                inspectRepository(repository);
            } catch (Exception error) {
                System.err.println("CodeLens PR monitor failed for "
                        + repository.getFullName() + ": " + error.getMessage());
            }
        }
    }

    private void inspectRepository(ConnectedRepository repository) {
        // The analysis service owns the GitHub client; PR listing is exposed through it.
        List<Map<String, Object>> pullRequests =
                analysisService.getOpenPullRequests(repository.getOwner(), repository.getRepoName());

        for (Map<String, Object> pullRequest : pullRequests) {
            Object numberValue = pullRequest.get("number");
            if (!(numberValue instanceof Number)) continue;

            int number = ((Number) numberValue).intValue();
            Object headObject = pullRequest.get("head");
            if (!(headObject instanceof Map<?, ?>)) continue;
            Object shaObject = ((Map<?, ?>) headObject).get("sha");
            if (!(shaObject instanceof String)) continue;

            String sha = (String) shaObject;
            String fullName = repository.getFullName();

            Optional<CodeReview> existing =
                    codeReviewRepository.findFirstByRepositoryNameIgnoreCaseAndPullRequestNumberOrderByCreatedAtDesc(
                            fullName, number);

            if (existing.isPresent() && sha.equals(existing.get().getHeadSha())
                    && "COMPLETED".equalsIgnoreCase(existing.get().getStatus())) {
                continue;
            }

            CodeReview review = existing.orElseGet(CodeReview::new);
            try {
                analysisService.analyze(repository.getOwner(), repository.getRepoName(),
                        number, sha, review);
            } catch (IOException | RuntimeException error) {
                review.setRepositoryName(fullName);
                review.setPullRequestNumber(number);
                review.setHeadSha(sha);
                review.setStatus("FAILED");
                codeReviewRepository.save(review);
                System.err.println("CodeLens could not analyze " + fullName
                        + " PR #" + number + ": " + error.getMessage());
            }
        }
    }
}
