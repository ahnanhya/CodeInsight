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
        List<CodeFinding> allFindings = codeFindingRepository.findByCodeReviewId(review.getId());
        List<CodeFinding> securityFindings = allFindings.stream().filter(this::isSecurityFinding).toList();
        List<Map<String, Object>> findingMaps = securityFindings.stream().map(this::buildFinding).toList();
        int critical = count(securityFindings, "CRITICAL");
        int high = count(securityFindings, "HIGH");
        int medium = count(securityFindings, "MEDIUM");
        int low = count(securityFindings, "LOW");
        int riskScore = Math.min(100, critical * 25 + high * 12 + medium * 5 + low * 2);
        Map<String, Object> scan = new LinkedHashMap<>();
        scan.put("id", review.getId()); scan.put("repositoryName", review.getRepositoryName());
        scan.put("scannedAt", review.getCreatedAt());
        scan.put("filesScanned", review.getAnalyzedLinesOfCode() == null ? 0 : review.getAnalyzedLinesOfCode());
        scan.put("riskScore", riskScore); scan.put("criticalCount", critical); scan.put("highCount", high);
        scan.put("mediumCount", medium); scan.put("lowCount", low);
        scan.put("totalFindings", securityFindings.size()); scan.put("findings", findingMaps);
        scan.put("analysisType", "Static source-pattern security analysis");
        return scan;
    }

    private int count(List<CodeFinding> items, String severity) {
        return (int) items.stream().filter(item -> severity.equalsIgnoreCase(item.getSeverity())).count();
    }

    private boolean isSecurityFinding(CodeFinding finding) {
        String value = ((finding.getIssueType() == null ? "" : finding.getIssueType()) + " "
                + (finding.getDescription() == null ? "" : finding.getDescription())).toLowerCase(java.util.Locale.ROOT);
        return value.matches("(?s).*(security|credential|secret|sql|injection|deserial|shell|command|tls|ssl|crypto|hash|unsafe|execution|permission|path traversal|xss|csrf|xxe|ldap|redirect|random|weak).*");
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
        String rule = finding.getIssueType() == null ? "" : finding.getIssueType().toUpperCase(java.util.Locale.ROOT);
        result.put("category", rule.contains("CREDENTIAL") || rule.contains("SECRET") ? "Secrets"
                : rule.contains("SQL") || rule.contains("INJECTION") ? "Injection"
                : rule.contains("DESERIALIZATION") ? "Deserialization"
                : rule.contains("COMMAND") || rule.contains("EXECUTION") ? "Command execution"
                : rule.contains("CRYPTO") || rule.contains("TLS") ? "Cryptography / transport"
                : "Unsafe coding pattern");
        result.put("cwe", rule.contains("CREDENTIAL") ? "CWE-798"
                : rule.contains("SQL") ? "CWE-89"
                : rule.contains("DESERIALIZATION") ? "CWE-502"
                : rule.contains("COMMAND") || rule.contains("EXECUTION") ? "CWE-78"
                : rule.contains("TLS") ? "CWE-295" : null);
        return result;
    }
}
