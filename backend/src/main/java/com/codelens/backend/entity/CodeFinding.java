//Each CodeFinding represents one problem found during a code review.
// Later, when your system analyzes a GitHub Pull Request,
// It can save the issue type, description, file name, line number, severity and AI recommendation in MySQL.
// Each CodeFinding is linked to a CodeReview.

// For example, one Pull Request might have:
// - Finding 1: Empty catch block.
// - Finding 2: Long method.
// - Finding 3: Poor naming convention.

// The @ManyToOne relationship connects multiple findings to one CodeReview.

package com.codelens.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "code_findings")
public class CodeFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "programming_language", length = 20)
    private String language;

    private String issueType;

    private String description;

    private String fileName;

    private Integer lineNumber;

    private String severity;

    @Lob
    @Column(name = "ai_recommendation", columnDefinition = "LONGTEXT")
    private String aiRecommendation;

    @ManyToOne
    @JoinColumn(name = "code_review_id")
    private CodeReview codeReview;

    public CodeFinding() {
    }

    public Long getId() {
        return id;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getIssueType() {
        return issueType;
    }

    public void setIssueType(String issueType) {
        this.issueType = issueType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public Integer getLineNumber() {
        return lineNumber;
    }

    public void setLineNumber(Integer lineNumber) {
        this.lineNumber = lineNumber;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getAiRecommendation() {
        return aiRecommendation;
    }

    public void setAiRecommendation(String aiRecommendation) {
        this.aiRecommendation = aiRecommendation;
    }

    public CodeReview getCodeReview() {
        return codeReview;
    }

    public void setCodeReview(CodeReview codeReview) {
        this.codeReview = codeReview;
    }
}
