
package com.codelens.backend.controller;

import java.util.List;
import java.util.Map;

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

        List<CodeReview> reviews = codeReviewRepository.findAll();
        List<CodeFinding> findings = codeFindingRepository.findAll();

        double totalScore = 0;
        int scoredReviews = 0;

        for (CodeReview review : reviews) {
            if (review.getQualityScore() != null) {
                totalScore += review.getQualityScore();
                scoredReviews++;
            }
        }

        double averageQualityScore = scoredReviews > 0
                ? totalScore / scoredReviews
                : 0.0;

        return Map.of(
                "totalReviews", reviews.size(),
                "totalFindings", findings.size(),
                "averageQualityScore", averageQualityScore
        );
    }
}
