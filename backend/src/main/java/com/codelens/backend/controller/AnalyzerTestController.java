
package com.codelens.backend.controller;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.service.CodeFindingService;
import com.codelens.backend.service.CodeReviewService;
import com.codelens.backend.service.JavaCodeAnalyzer;

@RestController
@RequestMapping("/api/analyzer")
@CrossOrigin(origins = "http://localhost:5173")
public class AnalyzerTestController {

    private final JavaCodeAnalyzer javaCodeAnalyzer;
    private final CodeReviewService codeReviewService;
    private final CodeFindingService codeFindingService;

    public AnalyzerTestController(
            JavaCodeAnalyzer javaCodeAnalyzer,
            CodeReviewService codeReviewService,
            CodeFindingService codeFindingService) {

        this.javaCodeAnalyzer = javaCodeAnalyzer;
        this.codeReviewService = codeReviewService;
        this.codeFindingService = codeFindingService;
    }

    @GetMapping("/test/{reviewId}")
    public List<CodeFinding> testAnalyzer(
            @PathVariable Long reviewId) throws IOException {

        return analyzeJavaFile(
                reviewId,
                new File("test-samples/Sample.java")
        );
    }

    @PostMapping("/analyze/{reviewId}")
    public List<CodeFinding> analyzeFile(
            @PathVariable Long reviewId,
            @RequestParam String filePath) throws IOException {

        File javaFile = new File(filePath);

        if (!javaFile.exists() || !javaFile.isFile()
                || !javaFile.getName().endsWith(".java")) {
            throw new IllegalArgumentException(
                    "Please provide a valid Java file path."
            );
        }

        return analyzeJavaFile(reviewId, javaFile);
    }

    private List<CodeFinding> analyzeJavaFile(
            Long reviewId,
            File javaFile) throws IOException {

        CodeReview review =
                codeReviewService.getReviewById(reviewId);

        List<CodeFinding> findings =
                javaCodeAnalyzer.analyzeFile(javaFile);

        List<CodeFinding> savedFindings = new ArrayList<>();

        for (CodeFinding finding : findings) {

            finding.setCodeReview(review);

            CodeFinding savedFinding =
                    codeFindingService.saveFinding(finding);

            if (savedFinding != null) {
                savedFindings.add(savedFinding);
            }
        }

        review.setStatus("COMPLETED");
        codeReviewService.saveReview(review);

        return savedFindings;
    }
}
