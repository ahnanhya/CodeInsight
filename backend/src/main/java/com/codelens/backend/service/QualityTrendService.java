
package com.codelens.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;

import com.codelens.backend.dto.QualityTrendResponse;
import com.codelens.backend.dto.QualityTrendResponse.QualityTrendPoint;
import com.codelens.backend.dto.QualityTrendResponse.QualityTrendSummary;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.repository.CodeReviewRepository;

@Service
public class QualityTrendService {

    private final CodeReviewRepository codeReviewRepository;

    public QualityTrendService(CodeReviewRepository codeReviewRepository) {
        this.codeReviewRepository = codeReviewRepository;
    }

    public QualityTrendResponse getQualityTrends(String repositoryName) {

        List<CodeReview> reviews;

        if (repositoryName == null || repositoryName.isBlank()) {
            reviews = codeReviewRepository
                    .findByStatusIgnoreCaseAndQualityScoreIsNotNullOrderByCreatedAtAsc(
                            "COMPLETED");
        } else {
            reviews = codeReviewRepository
                    .findByStatusIgnoreCaseAndQualityScoreIsNotNullAndRepositoryNameIgnoreCaseOrderByCreatedAtAsc(
                            "COMPLETED", repositoryName.trim());
        }

        List<QualityTrendPoint> history = reviews.stream()
                .map(review -> new QualityTrendPoint(
                        review.getId(),
                        review.getRepositoryName(),
                        review.getPullRequestNumber(),
                        review.getQualityScore(),
                        review.getCreatedAt(),
                        review.getAnalyzedLinesOfCode()
                ))
                .toList();

        QualityTrendSummary summary = calculateSummary(reviews);

        return new QualityTrendResponse(summary, history);
    }

    private QualityTrendSummary calculateSummary(List<CodeReview> reviews) {

        if (reviews.isEmpty()) {
            return new QualityTrendSummary(
                    0, null, null, null, null,
                    "INSUFFICIENT_DATA", null
            );
        }

        double total = 0;
        double highest = Double.MIN_VALUE;
        double lowest = Double.MAX_VALUE;

        for (CodeReview review : reviews) {
            double score = review.getQualityScore();

            total += score;
            highest = Math.max(highest, score);
            lowest = Math.min(lowest, score);
        }

        double latestScore = reviews.get(reviews.size() - 1).getQualityScore();
        double averageScore = total / reviews.size();

        String trendDirection = "INSUFFICIENT_DATA";
        Double scoreChange = null;

        if (reviews.size() >= 2) {

            double previousScore =
                    reviews.get(reviews.size() - 2).getQualityScore();

            scoreChange = round(latestScore - previousScore);

            if (scoreChange > 0) {
                trendDirection = "IMPROVING";
            } else if (scoreChange < 0) {
                trendDirection = "DECLINING";
            } else {
                trendDirection = "STABLE";
            }
        }

        return new QualityTrendSummary(
                reviews.size(),
                round(latestScore),
                round(averageScore),
                round(highest),
                round(lowest),
                trendDirection,
                scoreChange
        );
    }

    private double round(double value) {
        return BigDecimal.valueOf(value)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
