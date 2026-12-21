package com.codelens.backend.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.repository.CodeFindingRepository;

@Service
public class CodeFindingService {

    private final CodeFindingRepository codeFindingRepository;

    public CodeFindingService(CodeFindingRepository codeFindingRepository) {
        this.codeFindingRepository = codeFindingRepository;
    }

    public boolean findingExists(CodeFinding codeFinding) {
        Long reviewId = codeFinding.getCodeReview().getId();
        return codeFindingRepository
                .existsByCodeReview_IdAndIssueTypeAndFileNameAndLineNumberAndDescription(
                        reviewId, codeFinding.getIssueType(), codeFinding.getFileName(),
                        codeFinding.getLineNumber(), codeFinding.getDescription());
    }

    public CodeFinding saveFinding(CodeFinding codeFinding) {
        if (findingExists(codeFinding)) {
            return null;
        }
        return codeFindingRepository.save(codeFinding);
    }

    /** Replaces findings in one short transaction, after analysis has fully succeeded. */
    @Transactional
    public List<CodeFinding> replaceFindingsForReview(Long reviewId, List<CodeFinding> findings) {
        codeFindingRepository.deleteByCodeReview_Id(reviewId);
        return codeFindingRepository.saveAll(findings);
    }

    public List<CodeFinding> getAllFindings() {
        return codeFindingRepository.findAll();
    }

    public List<CodeFinding> getFindingsByReviewId(Long reviewId) {
        return codeFindingRepository.findByCodeReviewId(reviewId);
    }

    @Transactional
    public void deleteFindingsByReviewId(Long reviewId) {
        codeFindingRepository.deleteByCodeReview_Id(reviewId);
    }

    public void deleteFinding(Long id) {
        if (!codeFindingRepository.existsById(id)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND, "Code finding not found");
        }
        codeFindingRepository.deleteById(id);
    }
}
