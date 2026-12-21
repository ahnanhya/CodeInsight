package com.codelens.backend.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.service.CodeFindingService;
import com.codelens.backend.service.CodeReviewService;
import com.codelens.backend.service.PullRequestAnalysisService;

@RestController
@RequestMapping("/api/github")
public class GitHubCodeAnalysisController {

    private final CodeReviewService codeReviewService;
    private final CodeFindingService codeFindingService;
    private final PullRequestAnalysisService pullRequestAnalysisService;
    private final ObjectMapper objectMapper;

    public GitHubCodeAnalysisController(
            CodeReviewService codeReviewService,
            CodeFindingService codeFindingService,
            PullRequestAnalysisService pullRequestAnalysisService,
            ObjectMapper objectMapper) {
        this.codeReviewService = codeReviewService;
        this.codeFindingService = codeFindingService;
        this.pullRequestAnalysisService = pullRequestAnalysisService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/analyze/{reviewId}/{pullRequestNumber}")
    public List<CodeFinding> analyzePullRequest(
            @PathVariable Long reviewId,
            @PathVariable int pullRequestNumber) throws IOException {

        CodeReview review = codeReviewService.getReviewById(reviewId);
        String repositoryName = review.getRepositoryName();
        String[] parts = repositoryName == null ? new String[0] : repositoryName.split("/", 2);

        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Repository must use owner/repository format.");
        }
        if (review.getPullRequestNumber() == null
                || review.getPullRequestNumber() != pullRequestNumber) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Pull request number does not match the review.");
        }

        // Manual and scheduled analysis now use the exact same lock and analysis pipeline.
        CodeReview completedReview = pullRequestAnalysisService.analyze(
                parts[0], parts[1], pullRequestNumber, review.getHeadSha(), review);

        return codeFindingService.getFindingsByReviewId(completedReview.getId());
    }

    @ExceptionHandler(HttpStatusCodeException.class)
    public ResponseEntity<Map<String, String>> handleGitHubApiError(
            HttpStatusCodeException error) {
        int upstreamStatus = error.getStatusCode().value();
        String githubMessage = extractGitHubMessage(error.getResponseBodyAsString());
        String message;

        if (upstreamStatus == 401) {
            message = "GitHub rejected the request (HTTP 401). Verify the backend "
                    + "GITHUB_TOKEN is valid and authorized for this repository.";
        } else if (upstreamStatus == 403) {
            message = "GitHub denied access to this pull request (HTTP 403). Check that "
                    + "GITHUB_TOKEN has Pull requests: read and Contents: read access "
                    + "to this repository, and check the GitHub API rate limit.";
        } else {
            message = "GitHub API request failed (HTTP " + upstreamStatus + ").";
        }

        if (!githubMessage.isBlank()) {
            message += " GitHub reported: " + githubMessage;
        }

        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("message", message));
    }

    private String extractGitHubMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "";
        }

        try {
            JsonNode response = objectMapper.readTree(responseBody);
            return response.path("message").asText("");
        } catch (JsonProcessingException exception) {
            return "";
        }
    }
}
