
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

        // Cache one AI recommendation per issue type.
        Map<String, String> recommendationCache = new HashMap<>();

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

            Path tempFile =
                    Files.createTempFile("codelens-", ".java");

            try {
                Files.writeString(tempFile, sourceCode);

                List<CodeFinding> findings =
                        javaCodeAnalyzer.analyzeFile(tempFile.toFile());

                for (CodeFinding finding : findings) {

                    finding.setFileName(fileName);
                    finding.setCodeReview(review);

                    // Check duplicates before calling Ollama.
                    if (codeFindingService.findingExists(finding)) {
                        continue;
                    }

                    String issueType = finding.getIssueType();

                    // Reuse a cached recommendation when available.
                    if (recommendationCache.containsKey(issueType)) {

                        finding.setAiRecommendation(
                                recommendationCache.get(issueType)
                        );

                    } else {

                        // Generate one recommendation for this issue type.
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

                            // Preserve and cache the existing fallback.
                            recommendationCache.put(
                                    issueType,
                                    finding.getAiRecommendation()
                            );
                        }
                    }

                    // Save the finding in MySQL.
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

        // Existing quality-score calculation remains unchanged.
        int deduction = 0;

        List<CodeFinding> allFindings =
                codeFindingService.getFindingsByReviewId(reviewId);

        for (CodeFinding finding : allFindings) {

            if ("LOW".equalsIgnoreCase(finding.getSeverity())) {
                deduction += 2;
            } else if ("MEDIUM".equalsIgnoreCase(finding.getSeverity())) {
                deduction += 5;
            } else if ("HIGH".equalsIgnoreCase(finding.getSeverity())) {
                deduction += 10;
            }
        }

        double qualityScore = Math.max(0, 100 - deduction);

        review.setQualityScore(qualityScore);
        review.setStatus("COMPLETED");

        codeReviewService.saveReview(review);

        return savedFindings;
    }
}
