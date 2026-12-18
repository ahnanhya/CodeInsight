package com.codelens.backend.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;

@Service
public class PullRequestAnalysisService {

    private static final double SCORE_PENALTY_FACTOR = 50.0;

    private final GitHubService gitHubService;
    private final JavaCodeAnalyzer javaCodeAnalyzer;
    private final CodeReviewService codeReviewService;
    private final CodeFindingService codeFindingService;
    private final OllamaAIService ollamaAIService;

    public PullRequestAnalysisService(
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

    public List<Map<String, Object>> getOpenPullRequests(String owner, String repository) {
        return gitHubService.getPullRequests(owner, repository);
    }

    @Transactional
    public void analyze(String owner, String repository, int pullRequestNumber,
                        String headSha, CodeReview review) throws IOException {

        review.setRepositoryName(owner + "/" + repository);
        review.setPullRequestNumber(pullRequestNumber);
        review.setHeadSha(headSha);
        review.setStatus("IN_PROGRESS");
        codeReviewService.saveReview(review);

        // A changed PR is a fresh snapshot: remove stale findings before saving the new scan.
        codeFindingService.deleteFindingsByReviewId(review.getId());

        List<Map<String, Object>> files =
                gitHubService.getPullRequestFiles(owner, repository, pullRequestNumber);

        Map<String, String> recommendationCache = new HashMap<>();
        int analyzedLinesOfCode = 0;

        for (Map<String, Object> file : files) {
            String fileName = (String) file.get("filename");
            String status = (String) file.get("status");
            String rawUrl = (String) file.get("contents_url");

            if (fileName == null || !fileName.toLowerCase().endsWith(".java")
                    || "removed".equalsIgnoreCase(status) || rawUrl == null) {
                continue;
            }

            String sourceCode = gitHubService.getFileContent(rawUrl);
            analyzedLinesOfCode += (int) sourceCode.lines().filter(line -> !line.isBlank()).count();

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
                            // Analysis must still complete when the optional local AI service is unavailable.
                            String fallback = finding.getAiRecommendation();
                            recommendationCache.put(issueType, fallback);
                        }
                    }
                    codeFindingService.saveFinding(finding);
                }
            } finally {
                Files.deleteIfExists(tempFile);
            }
        }

        List<CodeFinding> findings = codeFindingService.getFindingsByReviewId(review.getId());
        int weightedIssuePoints = 0;
        for (CodeFinding finding : findings) {
            String severity = finding.getSeverity();
            if ("HIGH".equalsIgnoreCase(severity)) weightedIssuePoints += 10;
            else if ("MEDIUM".equalsIgnoreCase(severity)) weightedIssuePoints += 4;
            else if ("LOW".equalsIgnoreCase(severity)) weightedIssuePoints += 1;
        }

        double score = analyzedLinesOfCode <= 0 ? 0.0
                : Math.max(0.0, 100.0 - ((weightedIssuePoints * SCORE_PENALTY_FACTOR)
                        / analyzedLinesOfCode));
        review.setAnalyzedLinesOfCode(analyzedLinesOfCode);
        review.setQualityScore(Math.round(score * 100.0) / 100.0);
        review.setStatus("COMPLETED");
        codeReviewService.saveReview(review);
    }
}
