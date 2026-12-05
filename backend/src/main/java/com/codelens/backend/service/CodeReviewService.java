
package com.codelens.backend.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.repository.CodeReviewRepository;

@Service
public class CodeReviewService {

    private final CodeReviewRepository codeReviewRepository;

    public CodeReviewService(CodeReviewRepository codeReviewRepository) {
        this.codeReviewRepository = codeReviewRepository;
    }

    public CodeReview saveReview(CodeReview codeReview) {
        return codeReviewRepository.save(codeReview);
    }

    public List<CodeReview> getAllReviews() {
        return codeReviewRepository.findAll();
    }

    public CodeReview getReviewById(Long id) {
        return codeReviewRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Code review not found"));
    }

    public void deleteReview(Long id) {
        codeReviewRepository.deleteById(id);
    }
}
