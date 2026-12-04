// What this API will provide
// - /api/analytics/issue-types — counts for all 10 issue types.
// - /api/analytics/severity — counts for HIGH, MEDIUM and LOW findings.

package com.codelens.backend.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.repository.CodeFindingRepository;

@RestController
@RequestMapping("/api/analytics")
@CrossOrigin(origins = "http://localhost:5173")
public class AnalyticsController {

    private final CodeFindingRepository codeFindingRepository;

    public AnalyticsController(
            CodeFindingRepository codeFindingRepository) {
        this.codeFindingRepository = codeFindingRepository;
    }

    @GetMapping("/issue-types")
    public Map<String, Long> getIssueTypeAnalytics() {

        Map<String, Long> issueTypeCounts = new HashMap<>();

        String[] issueTypes = {
            "EMPTY_CATCH_BLOCK",
            "LONG_METHOD",
            "POOR_VARIABLE_NAMING",
            "POOR_METHOD_NAMING",
            "EMPTY_METHOD",
            "MAGIC_NUMBER",
            "TOO_MANY_PARAMETERS",
            "DUPLICATE_CODE",
            "UNUSED_VARIABLE",
            "DEEP_NESTING"
        };

        for (String issueType : issueTypes) {
            long count = codeFindingRepository.countByIssueType(issueType);
            issueTypeCounts.put(issueType, count);
        }

        return issueTypeCounts;
    }

    @GetMapping("/severity")
    public Map<String, Long> getSeverityAnalytics() {

        Map<String, Long> severityCounts = new HashMap<>();

        severityCounts.put(
            "HIGH", codeFindingRepository.countBySeverity("HIGH"));

        severityCounts.put(
            "MEDIUM", codeFindingRepository.countBySeverity("MEDIUM"));

        severityCounts.put(
            "LOW", codeFindingRepository.countBySeverity("LOW"));

        return severityCounts;
    }
}
