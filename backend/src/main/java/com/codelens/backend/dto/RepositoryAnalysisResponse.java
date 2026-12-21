package com.codelens.backend.dto;

import java.util.List;
import java.util.Map;

import com.codelens.backend.entity.CodeFinding;

public record RepositoryAnalysisResponse(
        Long reviewId,
        String repository,
        String branch,
        String treeSha,
        int analyzedFiles,
        int analyzedLines,
        double qualityScore,
        Map<String, Integer> filesByLanguage,
        List<CodeFinding> findings) {
}
