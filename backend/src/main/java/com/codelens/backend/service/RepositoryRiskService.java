package com.codelens.backend.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.repository.CodeFindingRepository;
import com.codelens.backend.repository.CodeReviewRepository;
import com.codelens.backend.repository.ConnectedRepositoryRepository;
import com.codelens.backend.repository.UserRepository;

/** Deterministic repository risk model based on the latest completed source analysis. */
@Service
public class RepositoryRiskService {
    private final ConnectedRepositoryService repositories;
    private final ConnectedRepositoryRepository repositoryStore;
    private final UserRepository users;
    private final CodeReviewRepository reviews;
    private final CodeFindingRepository findings;

    public RepositoryRiskService(ConnectedRepositoryService repositories,
            ConnectedRepositoryRepository repositoryStore, UserRepository users,
            CodeReviewRepository reviews, CodeFindingRepository findings) {
        this.repositories = repositories;
        this.repositoryStore = repositoryStore;
        this.users = users;
        this.reviews = reviews;
        this.findings = findings;
    }

    public Map<String, Object> risk(String email, Long repositoryId) {
        ConnectedRepository repo = repositories.getOwnedRepository(email, repositoryId);
        return assess(repo);
    }

    public Map<String, Object> crossRepository(String email) {
        var user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        List<Map<String, Object>> items = repositoryStore.findAllByUser_IdOrderByConnectedAtDesc(user.getId())
                .stream().map(this::assess).sorted(Comparator.comparingInt(
                        item -> -((Number) item.get("riskScore")).intValue())).toList();
        int total = items.stream().mapToInt(item -> ((Number) item.get("riskScore")).intValue()).sum();
        int average = items.isEmpty() ? 0 : (int) Math.round((double) total / items.size());
        long critical = items.stream().filter(item -> ((Number) item.get("riskScore")).intValue() >= 75).count();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryCount", items.size()); result.put("averageRiskScore", average);
        result.put("criticalRepositories", critical); result.put("repositories", items);
        result.put("generatedAt", LocalDateTime.now());
        return result;
    }

    private Map<String, Object> assess(ConnectedRepository repo) {
        CodeReview review = reviews
                .findFirstByRepositoryNameIgnoreCaseAndStatusIgnoreCaseAndPullRequestNumberIsNullOrderByCreatedAtDescIdDesc(
                        repo.getFullName(), "COMPLETED").orElse(null);
        List<CodeFinding> all = review == null ? List.of() : findings.findByCodeReviewId(review.getId());
        List<CodeFinding> security = all.stream().filter(this::isSecurityFinding).toList();
        int critical = count(security, "CRITICAL");
        int high = count(security, "HIGH");
        int medium = count(security, "MEDIUM");
        int low = count(security, "LOW");
        int qualityPenalty = review == null || review.getQualityScore() == null ? 0
                : (int) Math.round((100.0 - Math.max(0.0, Math.min(100.0, review.getQualityScore()))) * 0.20);
        int coveragePenalty = review == null ? 0
                : review.getAnalyzedLinesOfCode() == null || review.getAnalyzedLinesOfCode() == 0 ? 12
                : review.getAnalyzedLinesOfCode() < 100 ? 8 : 0;
        int score = Math.min(100, critical * 25 + high * 12 + medium * 5 + low * 2
                + qualityPenalty + coveragePenalty);
        String level = score >= 75 ? "CRITICAL" : score >= 50 ? "HIGH" : score >= 25 ? "MODERATE" : "LOW";

        List<Map<String, Object>> securityItems = new ArrayList<>();
        for (CodeFinding finding : security) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", finding.getId()); item.put("rule", finding.getIssueType());
            item.put("severity", finding.getSeverity()); item.put("message", finding.getDescription());
            item.put("file", finding.getFileName()); item.put("line", finding.getLineNumber());
            item.put("recommendation", finding.getAiRecommendation());
            item.put("category", category(finding)); securityItems.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", repo.getId()); result.put("repositoryName", repo.getFullName());
        result.put("defaultBranch", repo.getDefaultBranch()); result.put("riskScore", score);
        result.put("riskLevel", level); result.put("reviewId", review == null ? null : review.getId());
        result.put("scannedAt", review == null ? null : review.getCreatedAt());
        result.put("qualityScore", review == null ? null : review.getQualityScore());
        result.put("filesOrLinesAnalysed", review == null ? 0 : review.getAnalyzedLinesOfCode());
        result.put("securityFindingCount", security.size()); result.put("criticalCount", critical);
        result.put("highCount", high); result.put("mediumCount", medium); result.put("lowCount", low);
        result.put("findings", securityItems);
        result.put("riskFactors", List.of(
                factor("Critical security findings", critical, 25),
                factor("High security findings", high, 12),
                factor("Medium security findings", medium, 5),
                factor("Low security findings", low, 2),
                Map.of("name", "Code quality penalty", "contribution", qualityPenalty, "detail", "20% of the inverse latest quality score"),
                Map.of("name", "Analysis coverage", "contribution", coveragePenalty, "detail", review == null ? "No completed analysis yet" : "Limited source coverage adds a penalty")));
        result.put("recommendations", recommendations(critical, high, medium, review));
        return result;
    }

    private Map<String, Object> factor(String name, int count, int weight) {
        return Map.of("name", name, "count", count, "weight", weight,
                "contribution", count * weight);
    }

    private List<String> recommendations(int critical, int high, int medium, CodeReview review) {
        List<String> items = new ArrayList<>();
        if (critical > 0) items.add("Fix critical security findings first and rotate any exposed credentials immediately.");
        if (high > 0) items.add("Prioritise high-severity injection, execution, deserialization and credential findings.");
        if (medium > 0) items.add("Review medium-severity findings and add regression tests for the affected paths.");
        if (review == null) items.add("Run a repository analysis to establish a risk baseline.");
        else {
            if (review.getAnalyzedLinesOfCode() != null && review.getAnalyzedLinesOfCode() < 100)
                items.add("Analysis coverage is small; review whether the repository contains additional supported source files.");
            if (review.getQualityScore() != null && review.getQualityScore() < 70.0)
                items.add("Improve the repository quality score by addressing maintainability findings alongside security issues.");
        }
        if (items.isEmpty()) items.add("No security patterns were flagged by the current source checks. Keep dependencies and deployment configuration reviewed separately.");
        return items;
    }

    private int count(List<CodeFinding> items, String severity) {
        return (int) items.stream().filter(item -> severity.equalsIgnoreCase(item.getSeverity())).count();
    }

    private boolean isSecurityFinding(CodeFinding finding) {
        String value = ((finding.getIssueType() == null ? "" : finding.getIssueType()) + " "
                + (finding.getDescription() == null ? "" : finding.getDescription())).toLowerCase(Locale.ROOT);
        return value.matches("(?s).*(security|credential|secret|sql|injection|deserial|shell|command|tls|ssl|crypto|hash|unsafe|execution|permission|path traversal|xss|csrf|xxe|ldap|redirect|random|weak).*" );
    }

    private String category(CodeFinding finding) {
        String value = (finding.getIssueType() + " " + finding.getDescription()).toLowerCase(Locale.ROOT);
        if (value.contains("secret") || value.contains("credential")) return "Secrets";
        if (value.contains("sql") || value.contains("injection")) return "Injection";
        if (value.contains("deserial")) return "Deserialization";
        if (value.contains("shell") || value.contains("command") || value.contains("execution")) return "Command execution";
        if (value.contains("tls") || value.contains("ssl") || value.contains("crypto") || value.contains("hash")) return "Cryptography / transport";
        return "Unsafe coding pattern";
    }
}
