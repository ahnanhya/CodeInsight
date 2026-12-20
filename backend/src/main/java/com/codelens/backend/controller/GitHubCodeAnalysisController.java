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

        CodeReview review = codeReviewService.getReviewById(reviewId);
        review.setStatus("IN_PROGRESS");
        codeReviewService.saveReview(review);

        try {
            String[] repositoryParts = review.getRepositoryName().split("/", 2);
            if (repositoryParts.length != 2 || repositoryParts[0].isBlank()
                    || repositoryParts[1].isBlank()) {
                throw new IllegalArgumentException("Repository must use owner/repository format.");
            }

            String owner = repositoryParts[0];
            String repository = repositoryParts[1];
            List<Map<String, Object>> files =
                    gitHubService.getPullRequestFiles(owner, repository, pullRequestNumber);

            // Build the complete new result first. Existing findings are not touched
            // unless GitHub retrieval and analysis both finish successfully.
            List<CodeFinding> newFindings = new ArrayList<>();
            Map<String, String> recommendationCache = new HashMap<>();
            int analyzedLinesOfCode = 0;

            for (Map<String, Object> file : files) {
                String fileName = (String) file.get("filename");
                String fileStatus = (String) file.get("status");
                String rawUrl = (String) file.get("contents_url");

                if (fileName == null || !fileName.toLowerCase().endsWith(".java")
                        || "removed".equalsIgnoreCase(fileStatus) || rawUrl == null) {
                    continue;
                }

                String sourceCode = gitHubService.getFileContent(rawUrl);
                analyzedLinesOfCode += (int) sourceCode.lines()
                        .filter(line -> !line.isBlank()).count();

                Path tempFile = Files.createTempFile("codelens-", ".java");
                try {
                    Files.writeString(tempFile, sourceCode);
                    List<CodeFinding> findings = javaCodeAnalyzer.analyzeFile(tempFile.toFile());

                    for (CodeFinding finding : findings) {
                        finding.setFileName(fileName);
                        finding.setCodeReview(review);
                        String issueType = finding.getIssueType();

                        if (recommendationCache.containsKey(issueType)) {
                            finding.setAiRecommendation(recommendationCache.get(issueType));
                        } else {
                            try {
                                String recommendation = ollamaAIService.generateRecommendation(
                                        finding.getIssueType(), finding.getDescription(), finding.getSeverity());
                                finding.setAiRecommendation(recommendation);
                                recommendationCache.put(issueType, recommendation);
                            } catch (Exception aiError) {
                                // AI is optional; retain the analyzer's fallback recommendation.
                                recommendationCache.put(issueType, finding.getAiRecommendation());
                            }
                        }
                        newFindings.add(finding);
                    }
                } finally {
                    Files.deleteIfExists(tempFile);
                }
            }

            int weightedIssuePoints = 0;
            for (CodeFinding finding : newFindings) {
                String severity = finding.getSeverity();
                if ("HIGH".equalsIgnoreCase(severity)) weightedIssuePoints += 10;
                else if ("MEDIUM".equalsIgnoreCase(severity)) weightedIssuePoints += 4;
                else if ("LOW".equalsIgnoreCase(severity)) weightedIssuePoints += 1;
            }

            double qualityScore = analyzedLinesOfCode <= 0 ? 0.0
                    : Math.max(0.0, 100.0 - ((weightedIssuePoints * SCORE_PENALTY_FACTOR)
                            / analyzedLinesOfCode));
            qualityScore = Math.round(qualityScore * 100.0) / 100.0;

            // Replace old findings atomically only after the new analysis is ready.
            codeFindingService.replaceFindingsForReview(review.getId(), newFindings);

            review.setAnalyzedLinesOfCode(analyzedLinesOfCode);
            review.setQualityScore(qualityScore);
            review.setStatus("COMPLETED");
            codeReviewService.saveReview(review);

            return codeFindingService.getFindingsByReviewId(review.getId());
        } catch (IOException | RuntimeException error) {
            review.setStatus("FAILED");
            codeReviewService.saveReview(review);
            throw error;
        }
    }
}
