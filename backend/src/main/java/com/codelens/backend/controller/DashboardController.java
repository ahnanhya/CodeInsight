
package com.codelens.backend.controller;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.repository.CodeFindingRepository;
import com.codelens.backend.repository.CodeReviewRepository;

@RestController
@RequestMapping("/api/dashboard")
@CrossOrigin(origins = "http://localhost:5173")
public class DashboardController {

    private final CodeReviewRepository codeReviewRepository;
    private final CodeFindingRepository codeFindingRepository;

    public DashboardController(
            CodeReviewRepository codeReviewRepository,
            CodeFindingRepository codeFindingRepository) {

        this.codeReviewRepository = codeReviewRepository;
        this.codeFindingRepository = codeFindingRepository;
    }

    @GetMapping("/stats")
    public Map<String, Object> getDashboardStats() {

        List<CodeReview> reviews = codeReviewRepository.findAllByOrderByCreatedAtDescIdDesc();
        List<CodeFinding> findings = codeFindingRepository.findAll();
        Set<String> countedReviewScopes = new HashSet<>();
        Set<Long> latestCompletedReviewIds = new HashSet<>();

        double totalScore = 0;
        int scoredReviews = 0;
        int totalFindings = 0;

        for (CodeReview review : reviews) {
            if (!"COMPLETED".equalsIgnoreCase(review.getStatus())) {
                continue;
            }

            String repositoryName = review.getRepositoryName();
            String scope = repositoryName == null
                    ? "review:" + review.getId()
                    : repositoryName.trim().toLowerCase(Locale.ROOT);
            scope += review.getPullRequestNumber() == null
                    ? "|repository"
                    : "|pr:" + review.getPullRequestNumber();
            if (!countedReviewScopes.add(scope)) {
                continue;
            }

            if (review.getId() != null) {
                latestCompletedReviewIds.add(review.getId());
            }
            if (review.getQualityScore() != null) {
                totalScore += review.getQualityScore();
                scoredReviews++;
            }
        }

        for (CodeFinding finding : findings) {
            if (finding.getCodeReview() != null
                    && latestCompletedReviewIds.contains(finding.getCodeReview().getId())) {
                totalFindings++;
            }
        }

        double averageQualityScore = scoredReviews > 0
                ? totalScore / scoredReviews
                : 0.0;

        return Map.of(
                "totalReviews", latestCompletedReviewIds.size(),
                "totalFindings", totalFindings,
                "averageQualityScore", averageQualityScore
        );
    }
}
