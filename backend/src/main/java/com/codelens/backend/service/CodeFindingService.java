
package com.codelens.backend.service;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.entity.CodeFinding;
import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.repository.CodeFindingRepository;
import com.codelens.backend.repository.CodeReviewRepository;

@Service
public class CodeFindingService {

    private final CodeFindingRepository codeFindingRepository;
    private final CodeReviewRepository codeReviewRepository;

    public CodeFindingService(
            CodeFindingRepository codeFindingRepository,
            CodeReviewRepository codeReviewRepository) {
        this.codeFindingRepository = codeFindingRepository;
        this.codeReviewRepository = codeReviewRepository;
    }

    public boolean findingExists(CodeFinding codeFinding) {
        Long reviewId = codeFinding.getCodeReview().getId();

        return codeFindingRepository
                .existsByCodeReview_IdAndIssueTypeAndFileNameAndLineNumberAndDescription(
                        reviewId,
                        codeFinding.getIssueType(),
                        codeFinding.getFileName(),
                        codeFinding.getLineNumber(),
                        codeFinding.getDescription());
    }

    public CodeFinding saveFinding(CodeFinding codeFinding) {
        if (findingExists(codeFinding)) {
            return null;
        }

        return codeFindingRepository.save(codeFinding);
    }

    /** Replaces findings in one short transaction, after analysis has fully succeeded. */
    @Transactional
    public List<CodeFinding> replaceFindingsForReview(
            Long reviewId,
            List<CodeFinding> findings) {

        codeFindingRepository.deleteByCodeReview_Id(reviewId);

        return codeFindingRepository.saveAll(findings);
    }

    public List<CodeFinding> getAllFindings() {
        return codeFindingRepository.findAll();
    }

    public List<CodeFinding> getFindingsByReviewId(Long reviewId) {
        return codeFindingRepository.findByCodeReviewId(reviewId);
    }

    /**
     * Returns findings from the latest completed repository scan.
     * Pull-request reviews are excluded.
     */
    public List<CodeFinding> getLatestFindingsByRepositoryName(
            String repositoryName) {

        if (repositoryName == null || repositoryName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Repository name is required.");
        }

        Optional<CodeReview> latestReview =
                codeReviewRepository
                        .findFirstByRepositoryNameIgnoreCaseAndPullRequestNumberIsNullAndStatusIgnoreCaseOrderByCreatedAtDescIdDesc(
                                repositoryName.trim(),
                                "COMPLETED");

        if (latestReview.isEmpty()) {
            return List.of();
        }

        return codeFindingRepository.findByCodeReviewId(
                latestReview.get().getId());
    }

    @Transactional
    public void deleteFindingsByReviewId(Long reviewId) {
        codeFindingRepository.deleteByCodeReview_Id(reviewId);
    }

    public void deleteFinding(Long id) {
        if (!codeFindingRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Code finding not found");
        }

        codeFindingRepository.deleteById(id);
    }
}
