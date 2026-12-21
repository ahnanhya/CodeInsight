package com.codelens.backend.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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

    public GitHubCodeAnalysisController(
            CodeReviewService codeReviewService,
            CodeFindingService codeFindingService,
            PullRequestAnalysisService pullRequestAnalysisService) {
        this.codeReviewService = codeReviewService;
        this.codeFindingService = codeFindingService;
        this.pullRequestAnalysisService = pullRequestAnalysisService;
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
}
