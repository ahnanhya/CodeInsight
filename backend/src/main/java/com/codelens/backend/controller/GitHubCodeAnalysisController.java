
package com.codelens.backend.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.service.CodeFindingService;
import com.codelens.backend.service.CodeReviewService;
import com.codelens.backend.service.GitHubService;
import com.codelens.backend.service.JavaCodeAnalyzer;
import com.codelens.backend.service.OllamaAIService;

@RestController
@RequestMapping("/api/github")
@CrossOrigin(origins = "http://localhost:5173")
public class GitHubCodeAnalysisController {

    private static final double SCORE_PENALTY_FACTOR = 50.0;

    private final GitHubService gitHubService;
    private final JavaCodeAnalyzer javaCodeAnalyzer;
    private final CodeReviewService codeReviewService;
    private final CodeFindingService codeFindingService;
    private final OllamaAIService ollamaAIService;

    public GitHubCodeAnalysisController(
            GitHubService gitHubService,
            JavaCodeAnalyzer javaCodeAnalyzer,
            CodeReviewService codeReviewService,
            CodeFindingService codeFindingService,
            OllamaAIService ollamaAIService) {

        this.gitHubService = gitHubService;
        this.javaCodeAnalyzer = javaCodeAnalyzer;
        this.codeReviewService = codeReviewService;
        this.codeFindingService = codeFindingService;
        this.ollamaAIService = ollamaAIService;
    }

    @PostMapping("/analyze/{reviewId}/{pullRequestNumber}")
    public List<CodeFinding> analyzePullRequest(
            @PathVariable Long reviewId,
            @PathVariable int pullRequestNumber) throws IOException {

        CodeReview review =
                codeReviewService.getReviewById(reviewId);

        List<Map<String, Object>> files =
                gitHubService.getPullRequestFiles(pullRequestNumber);

        List<CodeFinding> savedFindings = new ArrayList<>();

        Map<String, String> recommendationCache = new HashMap<>();

        int analyzedLinesOfCode = 0;

        review.setStatus("IN_PROGRESS");
        codeReviewService.saveReview(review);

        for (Map<String, Object> file : files) {

            String fileName = (String) file.get("filename");
            String status = (String) file.get("status");
            String rawUrl = (String) file.get("contents_url");

            if (fileName == null || !fileName.endsWith(".java")) {
                continue;
            }

            if ("removed".equals(status) || rawUrl == null) {
                continue;
            }

            String sourceCode =
                    gitHubService.getFileContent(rawUrl);

            // Count non-empty lines in analysed Java source.
            analyzedLinesOfCode += (int) sourceCode.lines()
                    .filter(line -> !line.isBlank())
                    .count();

            Path tempFile =
                    Files.createTempFile("codelens-", ".java");

            try {
                Files.writeString(tempFile, sourceCode);

                List<CodeFinding> findings =
                        javaCodeAnalyzer.analyzeFile(tempFile.toFile());

                for (CodeFinding finding : findings) {

                    finding.setFileName(fileName);
                    finding.setCodeReview(review);

                    // Prevent duplicate findings.
                    if (codeFindingService.findingExists(finding)) {
                        continue;
                    }

                    String issueType = finding.getIssueType();

                    // Reuse cached AI recommendations.
                    if (recommendationCache.containsKey(issueType)) {

                        finding.setAiRecommendation(
                                recommendationCache.get(issueType)
                        );

                    } else {

                        try {
                            String aiResponse =
                                    ollamaAIService.generateRecommendation(
                                            finding.getIssueType(),
                                            finding.getDescription(),
                                            finding.getSeverity()
                                    );

                            finding.setAiRecommendation(aiResponse);

                            recommendationCache.put(
                                    issueType,
                                    aiResponse
                            );

                        } catch (Exception e) {

                            System.err.println(
                                    "Ollama AI unavailable. Using fallback recommendation: "
                                            + e.getMessage()
                            );

                            recommendationCache.put(
                                    issueType,
                                    finding.getAiRecommendation()
                            );
                        }
                    }

                    // Save finding in MySQL.
                    CodeFinding savedFinding =
                            codeFindingService.saveFinding(finding);

                    if (savedFinding != null) {
                        savedFindings.add(savedFinding);
                    }
                }

            } finally {
                Files.deleteIfExists(tempFile);
            }
        }

        // Get all findings belonging to this review.
        List<CodeFinding> allFindings =
                codeFindingService.getFindingsByReviewId(reviewId);

        // Calculate severity-weighted issue points.
        int weightedIssuePoints = 0;

        for (CodeFinding finding : allFindings) {

            String severity = finding.getSeverity();

            if ("HIGH".equalsIgnoreCase(severity)) {
                weightedIssuePoints += 10;

            } else if ("MEDIUM".equalsIgnoreCase(severity)) {
                weightedIssuePoints += 4;

            } else if ("LOW".equalsIgnoreCase(severity)) {
                weightedIssuePoints += 1;
            }
        }

        // Save analysed code size.
        review.setAnalyzedLinesOfCode(analyzedLinesOfCode);

        double qualityScore;

        if (analyzedLinesOfCode <= 0) {

            qualityScore = 0.0;

        } else {

            // Calculate penalty according to code size.
            double penalty =
                    (weightedIssuePoints * SCORE_PENALTY_FACTOR)
                            / analyzedLinesOfCode;

            // Calculate quality score.
            qualityScore = Math.max(0.0, 100.0 - penalty);

            // Round to two decimal places.
            qualityScore =
                    Math.round(qualityScore * 100.0) / 100.0;
        }

        review.setQualityScore(qualityScore);
        review.setStatus("COMPLETED");

        codeReviewService.saveReview(review);

        return savedFindings;
    }
}
