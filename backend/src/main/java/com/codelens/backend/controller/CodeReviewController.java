// API endpoint	            Purpose
// POST /api/reviews	    Create a review
// GET /api/reviews	        Get all reviews
// GET /api/reviews/{id}	Get one review
// DELETE /api/reviews/{id}	Delete a review

package com.codelens.backend.controller;

import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.service.CodeReviewService;

@RestController
@RequestMapping("/api/reviews")
@CrossOrigin(origins = "http://localhost:5173")
public class CodeReviewController {

    private final CodeReviewService codeReviewService;

    public CodeReviewController(CodeReviewService codeReviewService) {
        this.codeReviewService = codeReviewService;
    }

    @PostMapping
    public CodeReview createReview(@RequestBody CodeReview codeReview) {
        return codeReviewService.saveReview(codeReview);
    }

    @GetMapping
    public List<CodeReview> getAllReviews() {
        return codeReviewService.getAllReviews();
    }

    @GetMapping("/{id}")
    public CodeReview getReviewById(@PathVariable Long id) {
        return codeReviewService.getReviewById(id);
    }

    @DeleteMapping("/{id}")
    public String deleteReview(@PathVariable Long id) {
        codeReviewService.deleteReview(id);
        return "Code review deleted successfully!";
    }
}
