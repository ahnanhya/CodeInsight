
package com.codelens.backend.controller;

import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.service.CodeFindingService;

@RestController
@RequestMapping("/api/findings")
@CrossOrigin(origins = "http://localhost:5173")
public class CodeFindingController {

    private final CodeFindingService codeFindingService;

    public CodeFindingController(CodeFindingService codeFindingService) {
        this.codeFindingService = codeFindingService;
    }

    @PostMapping
    public CodeFinding createFinding(@RequestBody CodeFinding codeFinding) {
        return codeFindingService.saveFinding(codeFinding);
    }

    @GetMapping
    public List<CodeFinding> getAllFindings() {
        return codeFindingService.getAllFindings();
    }

    @GetMapping("/review/{reviewId}")
    public List<CodeFinding> getFindingsByReviewId(
            @PathVariable Long reviewId) {

        return codeFindingService.getFindingsByReviewId(reviewId);
    }

    @GetMapping("/repository")
    public List<CodeFinding> getLatestFindingsByRepository(
            @RequestParam String repositoryName) {

        return codeFindingService.getLatestFindingsByRepositoryName(
                repositoryName);
    }

    @DeleteMapping("/{id}")
    public String deleteFinding(@PathVariable Long id) {
        codeFindingService.deleteFinding(id);

        return "Code finding deleted successfully!";
    }
}
