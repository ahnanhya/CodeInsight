//service can do
//- Save detected code issues.
//- Retrieve all code findings.
//- Retrieve findings belonging to a particular code review.
//- Delete a finding.

package com.codelens.backend.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.repository.CodeFindingRepository;

@Service
public class CodeFindingService {

    private final CodeFindingRepository codeFindingRepository;

    public boolean findingExists(CodeFinding codeFinding) {

    Long reviewId = codeFinding.getCodeReview().getId();

    return codeFindingRepository
            .existsByCodeReview_IdAndIssueTypeAndFileNameAndLineNumberAndDescription(
                    reviewId,
                    codeFinding.getIssueType(),
                    codeFinding.getFileName(),
                    codeFinding.getLineNumber(),
                    codeFinding.getDescription()
            );
    }


    public CodeFindingService(CodeFindingRepository codeFindingRepository) {
        this.codeFindingRepository = codeFindingRepository;
    }


    public CodeFinding saveFinding(CodeFinding codeFinding) {

        Long reviewId = codeFinding.getCodeReview().getId();

        boolean alreadyExists =
                codeFindingRepository
                        .existsByCodeReview_IdAndIssueTypeAndFileNameAndLineNumberAndDescription(
                                reviewId,
                                codeFinding.getIssueType(),
                                codeFinding.getFileName(),
                                codeFinding.getLineNumber(),
                                codeFinding.getDescription()
                        );

        if (alreadyExists) {
            return null;
        }

        return codeFindingRepository.save(codeFinding);
    }

    public List<CodeFinding> getAllFindings() {
        return codeFindingRepository.findAll();
    }

    public List<CodeFinding> getFindingsByReviewId(Long reviewId) {
        return codeFindingRepository.findByCodeReviewId(reviewId);
    }

    public void deleteFinding(Long id) {

        if (!codeFindingRepository.existsById(id)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND,
                "Code finding not found"
            );
        }
        codeFindingRepository.deleteById(id);
    }
}
