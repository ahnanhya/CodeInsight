
package com.codelens.backend.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.dto.RepositoryAnalysisResponse;
import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.entity.ConnectedRepository;

/** Performs a bounded, read-only source analysis of a connected GitHub repository. */
@Service
public class RepositoryAnalysisService {

    private static final int MAX_SOURCE_FILES = 250;
    private static final long MAX_FILE_BYTES = 1_000_000L;
    private static final long MAX_TOTAL_BYTES = 10_000_000L;

    private final GitHubService gitHubService;
    private final MultiLanguageCodeAnalyzer analyzer;
    private final CodeReviewService codeReviewService;
    private final CodeFindingService codeFindingService;
    private final OllamaAIService ollamaAIService;

    public RepositoryAnalysisService(
            GitHubService gitHubService,
            MultiLanguageCodeAnalyzer analyzer,
            CodeReviewService codeReviewService,
            CodeFindingService codeFindingService,
            OllamaAIService ollamaAIService) {
        this.gitHubService = gitHubService;
        this.analyzer = analyzer;
        this.codeReviewService = codeReviewService;
        this.codeFindingService = codeFindingService;
        this.ollamaAIService = ollamaAIService;
    }

    /**
     * Keeps compatibility with existing callers that do not supply a commit SHA.
     */
    public RepositoryAnalysisResponse analyze(
            ConnectedRepository repository,
            String requestedBranch) throws IOException {

        return analyze(repository, requestedBranch, null);
    }

    /**
     * Analyses a repository independently of pull requests.
     * The supplied commit SHA is stored so the background monitor can detect changes.
     */
    public RepositoryAnalysisResponse analyze(
            ConnectedRepository repository,
            String requestedBranch,
            String commitSha) throws IOException {

        String branch = requestedBranch == null || requestedBranch.isBlank()
                ? repository.getDefaultBranch()
                : requestedBranch.trim();

        if (branch == null || branch.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The connected repository does not have a default branch. Specify a branch.");
        }

        Map<String, Object> tree = gitHubService.getRepositoryTree(
                repository.getOwner(),
                repository.getRepoName(),
                branch);

        if (Boolean.TRUE.equals(tree.get("truncated"))) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "GitHub returned a truncated repository tree. Analyse a smaller branch or repository.");
        }

        Object treeObject = tree.get("tree");

        if (!(treeObject instanceof List<?> entries)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "GitHub did not return a valid repository tree.");
        }

        CodeReview review = new CodeReview();
        review.setRepositoryName(repository.getFullName());
        review.setHeadSha(commitSha);
        review.setStatus("IN_PROGRESS");

        Object treeSha = tree.get("sha");

        review = codeReviewService.saveReview(review);

        List<CodeFinding> findings = new ArrayList<>();
        Map<String, Integer> filesByLanguage = new LinkedHashMap<>();

        int analyzedFiles = 0;
        int analyzedLines = 0;
        long totalBytes = 0;

        Map<String, String> recommendationCache = new LinkedHashMap<>();

        try {
            for (Object item : entries) {

                if (!(item instanceof Map<?, ?> entry)
                        || !"blob".equals(entry.get("type"))
                        || !(entry.get("path") instanceof String path)
                        || !analyzer.supports(path)) {
                    continue;
                }

                if (analyzedFiles >= MAX_SOURCE_FILES) {
                    break;
                }

                long size = entry.get("size") instanceof Number number
                        ? number.longValue()
                        : 0L;

                if (size > MAX_FILE_BYTES || totalBytes + size > MAX_TOTAL_BYTES) {
                    continue;
                }

                String source = gitHubService.getFileContent(
                        repository.getOwner(),
                        repository.getRepoName(),
                        path,
                        branch);

                long actualBytes = source.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8).length;

                if (actualBytes > MAX_FILE_BYTES
                        || totalBytes + actualBytes > MAX_TOTAL_BYTES) {
                    continue;
                }

                totalBytes += actualBytes;

                String language = analyzer.languageFor(path);

                filesByLanguage.merge(language, 1, Integer::sum);

                analyzedFiles++;

                analyzedLines += (int) source.lines()
                        .filter(line -> !line.isBlank())
                        .count();

                List<CodeFinding> fileFindings = analyzer.analyze(path, source);

                for (CodeFinding finding : fileFindings) {

                    finding.setCodeReview(review);

                    String key = language + ":" + finding.getIssueType();

                    if (!recommendationCache.containsKey(key)) {
                        try {
                            recommendationCache.put(
                                    key,
                                    ollamaAIService.generateRecommendation(
                                            finding.getIssueType(),
                                            finding.getDescription(),
                                            finding.getSeverity()));
                        } catch (Exception aiError) {
                            recommendationCache.put(
                                    key,
                                    finding.getAiRecommendation());
                        }
                    }

                    String recommendation = recommendationCache.get(key);

                    if (recommendation != null && !recommendation.isBlank()) {
                        finding.setAiRecommendation(recommendation);
                    }

                    findings.add(finding);
                }
            }

            int weighted = 0;

            for (CodeFinding finding : findings) {
                String severity = finding.getSeverity();

                if ("HIGH".equalsIgnoreCase(severity)) {
                    weighted += 10;
                } else if ("MEDIUM".equalsIgnoreCase(severity)) {
                    weighted += 4;
                } else if ("LOW".equalsIgnoreCase(severity)) {
                    weighted += 1;
                }
            }

            double score = analyzedLines == 0
                    ? 0.0
                    : Math.max(
                            0.0,
                            100.0 - ((weighted * 50.0) / analyzedLines));

            codeFindingService.replaceFindingsForReview(
                    review.getId(),
                    findings);

            review.setAnalyzedLinesOfCode(analyzedLines);
            review.setQualityScore(
                    Math.round(score * 100.0) / 100.0);
            review.setStatus("COMPLETED");

            codeReviewService.saveReview(review);

            String responseSha = commitSha != null && !commitSha.isBlank()
                    ? commitSha
                    : treeSha instanceof String value ? value : null;

            return new RepositoryAnalysisResponse(
                    review.getId(),
                    repository.getFullName(),
                    branch,
                    responseSha,
                    analyzedFiles,
                    analyzedLines,
                    review.getQualityScore(),
                    filesByLanguage,
                    findings);

        } catch (IOException | RuntimeException error) {

            review.setStatus("FAILED");
            codeReviewService.saveReview(review);

            throw error;
        }
    }
}
