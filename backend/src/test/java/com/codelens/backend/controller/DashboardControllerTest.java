package com.codelens.backend.controller;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.repository.CodeFindingRepository;
import com.codelens.backend.repository.CodeReviewRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardControllerTest {

    @Test
    void countsFindingsOnlyFromLatestCompletedScanPerRepositoryAndPullRequest() {
        CodeReview latest = review(2L, "acme/project", null, "COMPLETED", 90.0);
        CodeReview old = review(1L, "ACME/PROJECT", null, "COMPLETED", 70.0);
        CodeReview pullRequest = review(3L, "acme/project", 12, "COMPLETED", 80.0);

        CodeFinding latestFinding = finding(latest);
        CodeFinding oldFindingOne = finding(old);
        CodeFinding oldFindingTwo = finding(old);
        CodeFinding pullRequestFinding = finding(pullRequest);

        CodeReviewRepository reviews = mock(CodeReviewRepository.class);
        CodeFindingRepository findings = mock(CodeFindingRepository.class);
        when(reviews.findAllByOrderByCreatedAtDescIdDesc())
                .thenReturn(List.of(latest, old, pullRequest));
        when(findings.findAll()).thenReturn(
                List.of(latestFinding, oldFindingOne, oldFindingTwo, pullRequestFinding));

        var stats = new DashboardController(reviews, findings).getDashboardStats();

        assertThat(stats.get("totalReviews")).isEqualTo(2);
        assertThat(stats.get("totalFindings")).isEqualTo(2);
        assertThat(stats.get("averageQualityScore")).isEqualTo(85.0);
    }

    private CodeReview review(
            Long id, String repository, Integer pullRequest, String status, Double quality) {
        CodeReview review = new CodeReview();
        ReflectionTestUtils.setField(review, "id", id);
        review.setRepositoryName(repository);
        review.setPullRequestNumber(pullRequest);
        review.setStatus(status);
        review.setQualityScore(quality);
        return review;
    }

    private CodeFinding finding(CodeReview review) {
        CodeFinding finding = new CodeFinding();
        finding.setCodeReview(review);
        return finding;
    }
}
