package com.codelens.backend.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.stereotype.Service;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;

@Service
public class PullRequestAnalysisService {

    private static final double SCORE_PENALTY_FACTOR = 50.0;

    /* One in-process lock shared by manual analysis and the scheduled monitor. */
    private final ConcurrentHashMap<String, ReentrantLock> analysisLocks = new ConcurrentHashMap<>();

    private final GitHubService gitHubService;
    private final MultiLanguageCodeAnalyzer multiLanguageCodeAnalyzer;
    private final StaticAnalysisToolService staticAnalysisToolService;
    private final CodeReviewService codeReviewService;
    private final CodeFindingService codeFindingService;
    private final OllamaAIService ollamaAIService;

    public PullRequestAnalysisService(
            GitHubService gitHubService,
            MultiLanguageCodeAnalyzer multiLanguageCodeAnalyzer,
            StaticAnalysisToolService staticAnalysisToolService,
            CodeReviewService codeReviewService,
            CodeFindingService codeFindingService,
            OllamaAIService ollamaAIService) {
        this.gitHubService = gitHubService;
        this.multiLanguageCodeAnalyzer = multiLanguageCodeAnalyzer;
        this.staticAnalysisToolService = staticAnalysisToolService;
        this.codeReviewService = codeReviewService;
        this.codeFindingService = codeFindingService;
        this.ollamaAIService = ollamaAIService;
    }

    public List<Map<String, Object>> getOpenPullRequests(String owner, String repository) {
        return gitHubService.getPullRequests(owner, repository);
    }

    /**
     * Analyses a PR without holding a database transaction during GitHub, scanner,
     * or AI network/process work. The lock prevents the monitor and UI from
     * analysing the same repository + PR at the same time.
     */
    public CodeReview analyze(String owner, String repository, int pullRequestNumber,
                              String headSha, CodeReview requestedReview) throws IOException {
        String repositoryName = owner + "/" + repository;
        String lockKey = (repositoryName + "#" + pullRequestNumber).toLowerCase(Locale.ROOT);
        ReentrantLock lock = analysisLocks.computeIfAbsent(lockKey, ignored -> new ReentrantLock());

        if (!lock.tryLock()) {
            throw new AnalysisAlreadyRunningException(
                    "Analysis is already running for " + repositoryName + " PR #" + pullRequestNumber + ".");
        }

        try {
            requestedReview.setRepositoryName(repositoryName);
            requestedReview.setPullRequestNumber(pullRequestNumber);
            if (headSha != null && !headSha.isBlank()) {
                requestedReview.setHeadSha(headSha);
            }
            requestedReview.setStatus("IN_PROGRESS");

            // Use the canonical review row returned by the latest-review service.
            CodeReview review = codeReviewService.saveReview(requestedReview);

            try {
                List<Map<String, Object>> files =
                        gitHubService.getPullRequestFiles(owner, repository, pullRequestNumber);

                Map<String, String> recommendationCache = new HashMap<>();
                Map<String, String> javaSources = new HashMap<>();
                List<CodeFinding> collectedFindings = new ArrayList<>();
                int analyzedLinesOfCode = 0;

                for (Map<String, Object> file : files) {
                    String fileName = (String) file.get("filename");
                    String fileStatus = (String) file.get("status");
                    String rawUrl = (String) file.get("contents_url");

                    if (fileName == null || !multiLanguageCodeAnalyzer.supports(fileName)
                            || "removed".equalsIgnoreCase(fileStatus) || rawUrl == null) {
                        continue;
                    }

                    String sourceCode = gitHubService.getFileContent(rawUrl);
                    String language = multiLanguageCodeAnalyzer.languageFor(fileName);
                    if ("JAVA".equals(language)) {
                        javaSources.put(fileName, sourceCode);
                    }
                    analyzedLinesOfCode += (int) sourceCode.lines()
                            .filter(line -> !line.isBlank()).count();

                    List<CodeFinding> languageFindings =
                            multiLanguageCodeAnalyzer.analyze(fileName, sourceCode);
                    collectFindings(languageFindings, fileName, review,
                            recommendationCache, collectedFindings);
                }

                // Run PMD/Checkstyle against a generated project, never the PR's build scripts.
                if (!javaSources.isEmpty()) {
                    List<CodeFinding> toolFindings;
                    try {
                        toolFindings = staticAnalysisToolService.analyzeJavaSources(javaSources);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Java static analysis was interrupted.", interrupted);
                    }
                    collectFindings(toolFindings, null, review,
                            recommendationCache, collectedFindings);
                }

                List<CodeFinding> finalFindings = deduplicate(collectedFindings);
                int weightedIssuePoints = 0;
                for (CodeFinding finding : finalFindings) {
                    String severity = finding.getSeverity();
                    if ("HIGH".equalsIgnoreCase(severity)) {
                        weightedIssuePoints += 10;
                    } else if ("MEDIUM".equalsIgnoreCase(severity)) {
                        weightedIssuePoints += 4;
                    } else if ("LOW".equalsIgnoreCase(severity)) {
                        weightedIssuePoints += 1;
                    }
                }

                double score = analyzedLinesOfCode <= 0 ? 0.0
                        : Math.max(0.0, 100.0 - ((weightedIssuePoints * SCORE_PENALTY_FACTOR)
                                / analyzedLinesOfCode));

                // Existing findings remain untouched until every analysis stage succeeds.
                codeFindingService.replaceFindingsForReview(review.getId(), finalFindings);

                review.setAnalyzedLinesOfCode(analyzedLinesOfCode);
                review.setQualityScore(Math.round(score * 100.0) / 100.0);
                review.setStatus("COMPLETED");
                return codeReviewService.saveReview(review);
            } catch (IOException | RuntimeException error) {
                // Do not delete or replace the previous successful findings on failure.
                review.setStatus("FAILED");
                codeReviewService.saveReview(review);
                throw error;
            }
        } finally {
            lock.unlock();
        }
    }

    private void collectFindings(List<CodeFinding> findings, String fallbackFileName,
                                 CodeReview review, Map<String, String> recommendationCache,
                                 List<CodeFinding> collectedFindings) {
        if (findings == null) {
            return;
        }

        for (CodeFinding finding : findings) {
            if (fallbackFileName != null) {
                finding.setFileName(fallbackFileName);
            }
            finding.setCodeReview(review);
            if (finding.getLanguage() == null) {
                finding.setLanguage(multiLanguageCodeAnalyzer.languageFor(finding.getFileName()));
            }

            String issueType = (finding.getLanguage() == null ? "" : finding.getLanguage())
                    + ":" + finding.getIssueType();
            if (recommendationCache.containsKey(issueType)) {
                finding.setAiRecommendation(recommendationCache.get(issueType));
            } else {
                try {
                    String recommendation = ollamaAIService.generateRecommendation(
                            finding.getIssueType(), finding.getDescription(), finding.getSeverity());
                    finding.setAiRecommendation(recommendation);
                    recommendationCache.put(issueType, recommendation);
                } catch (Exception aiError) {
                    // AI is optional; keep the analyzer's fallback recommendation.
                    recommendationCache.put(issueType, finding.getAiRecommendation());
                }
            }
            collectedFindings.add(finding);
        }
    }

    private List<CodeFinding> deduplicate(List<CodeFinding> findings) {
        Map<String, CodeFinding> unique = new LinkedHashMap<>();
        for (CodeFinding finding : findings) {
            String key = String.join("\u001f",
                    Objects.toString(finding.getIssueType(), ""),
                    Objects.toString(finding.getFileName(), ""),
                    Objects.toString(finding.getLineNumber(), ""),
                    Objects.toString(finding.getDescription(), ""));
            unique.putIfAbsent(key, finding);
        }
        return new ArrayList<>(unique.values());
    }
}
