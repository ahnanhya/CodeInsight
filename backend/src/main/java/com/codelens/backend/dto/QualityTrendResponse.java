
package com.codelens.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record QualityTrendResponse(
        QualityTrendSummary summary,
        List<QualityTrendPoint> history
) {
    public record QualityTrendSummary(
            long totalAnalyses,
            Double latestScore,
            Double averageScore,
            Double highestScore,
            Double lowestScore,
            String trendDirection,
            Double scoreChange
    ) {
    }

    public record QualityTrendPoint(
            Long reviewId,
            String repositoryName,
            Integer pullRequestNumber,
            Double qualityScore,
            LocalDateTime createdAt,
            Integer analyzedLinesOfCode
    ) {
    }
}
