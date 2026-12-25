package com.codelens.backend.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.dto.RepositoryAnalysisResponse;
import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.repository.CodeFindingRepository;
import com.codelens.backend.repository.CodeReviewRepository;

@Service
public class SecurityScanService {

    private final ConnectedRepositoryService connectedRepositoryService;
    private final RepositoryAnalysisService repositoryAnalysisService;
    private final CodeReviewRepository codeReviews;
    private final CodeFindingRepository codeFindingRepository;

    public SecurityScanService(
            ConnectedRepositoryService connectedRepositoryService,
            RepositoryAnalysisService repositoryAnalysisService,
            CodeReviewRepository codeReviews,
            CodeFindingRepository codeFindingRepository) {
        this.connectedRepositoryService = connectedRepositoryService;
        this.repositoryAnalysisService = repositoryAnalysisService;
        this.codeReviews = codeReviews;
        this.codeFindingRepository = codeFindingRepository;
    }

    public Map<String, Object> scan(String email, Long repositoryId) throws IOException {
        ConnectedRepository repository =
                connectedRepositoryService.getOwnedRepository(email, repositoryId);
        RepositoryAnalysisResponse analysis =
                repositoryAnalysisService.analyze(repository, repository.getDefaultBranch());

        Optional<CodeReview> review = codeReviews
                .findById(analysis.reviewId());
        if (review.isPresent()) {
            return buildScan(review.get());
        }
        throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Security scan completed without a stored review.");
    }

    public Map<String, Object> latest(String email, Long repositoryId) {
        ConnectedRepository repository =
                connectedRepositoryService.getOwnedRepository(email, repositoryId);
        CodeReview review = codeReviews
                .findFirstByRepositoryNameIgnoreCaseAndStatusIgnoreCaseAndPullRequestNumberIsNullOrderByCreatedAtDescIdDesc(
                        repository.getFullName(), "COMPLETED")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No security scan has been completed for this repository."));
        return buildScan(review);
    }

    public List<Map<String, Object>> history(String email, Long repositoryId) {
        ConnectedRepository repository =
                connectedRepositoryService.getOwnedRepository(email, repositoryId);
        List<CodeReview> reviews = codeReviews
                .findAllByRepositoryNameIgnoreCaseAndStatusIgnoreCaseAndPullRequestNumberIsNullOrderByCreatedAtDescIdDesc(
                        repository.getFullName(), "COMPLETED");

        List<Map<String, Object>> history = new ArrayList<>();
        for (int i = 1; i < reviews.size(); i++) {
            history.add(buildScan(reviews.get(i)));
        }
        return history;
    }

    private Map<String, Object> buildScan(CodeReview review) {
        List<CodeFinding> findings =
                codeFindingRepository.findByCodeReviewId(review.getId());
        List<Map<String, Object>> findingMaps = findings.stream()
                .map(this::buildFinding)
                .toList();

        double quality = review.getQualityScore() == null
                ? 0.0
                : review.getQualityScore();
        int riskScore = (int) Math.round(Math.max(0.0, Math.min(100.0, 100.0 - quality)));

        Map<String, Object> scan = new LinkedHashMap<>();
        scan.put("id", review.getId());
        scan.put("repositoryName", review.getRepositoryName());
        scan.put("scannedAt", review.getCreatedAt());
        scan.put("filesScanned", review.getAnalyzedLinesOfCode() == null
                ? 0
                : review.getAnalyzedLinesOfCode());
        scan.put("riskScore", riskScore);
        scan.put("findings", findingMaps);
        return scan;
    }

    private Map<String, Object> buildFinding(CodeFinding finding) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", finding.getId());
        result.put("title", finding.getIssueType());
        result.put("rule", finding.getIssueType());
        result.put("severity", finding.getSeverity());
        result.put("message", finding.getDescription());
        result.put("file", finding.getFileName());
        result.put("line", finding.getLineNumber());
        result.put("recommendation", finding.getAiRecommendation());
        result.put("language", finding.getLanguage());
        return result;
    }
}
