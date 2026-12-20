package com.codelens.backend.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.entity.CodeReview;
import com.codelens.backend.repository.CodeFindingRepository;
import com.codelens.backend.repository.CodeReviewRepository;

@Service
public class CodeReviewService {

    private final CodeReviewRepository codeReviewRepository;
    private final CodeFindingRepository codeFindingRepository;

    public CodeReviewService(CodeReviewRepository codeReviewRepository,
                             CodeFindingRepository codeFindingRepository) {
        this.codeReviewRepository = codeReviewRepository;
        this.codeFindingRepository = codeFindingRepository;
    }

    /**
     * For GitHub PR reviews, reuse the newest review row and remove older rows
     * for the same repository/PR. Manual uploads (which have no PR number) remain separate.
     */
    @Transactional
    public CodeReview saveReview(CodeReview incoming) {
        String repositoryName = incoming.getRepositoryName();
        Integer pullRequestNumber = incoming.getPullRequestNumber();

        if (repositoryName == null || repositoryName.isBlank() || pullRequestNumber == null) {
            return codeReviewRepository.save(incoming);
        }

        List<CodeReview> existingReviews =
                codeReviewRepository.findAllByRepositoryNameIgnoreCaseAndPullRequestNumberOrderByCreatedAtDesc(
                        repositoryName.trim(), pullRequestNumber);

        if (existingReviews.isEmpty()) {
            incoming.setRepositoryName(repositoryName.trim());
            return codeReviewRepository.save(incoming);
        }

        // The newest review is the permanent record for this repository + PR.
        CodeReview latest = existingReviews.get(0);
        latest.setRepositoryName(repositoryName.trim());
        latest.setPullRequestNumber(pullRequestNumber);
        if (incoming.getStatus() != null) {
            latest.setStatus(incoming.getStatus());
            if ("PENDING".equalsIgnoreCase(incoming.getStatus())) {
                latest.setQualityScore(null);
                latest.setAnalyzedLinesOfCode(null);
            } else {
                if (incoming.getQualityScore() != null) latest.setQualityScore(incoming.getQualityScore());
                if (incoming.getAnalyzedLinesOfCode() != null) {
                    latest.setAnalyzedLinesOfCode(incoming.getAnalyzedLinesOfCode());
                }
            }
        }
        if (incoming.getHeadSha() != null && !incoming.getHeadSha().isBlank()) {
            latest.setHeadSha(incoming.getHeadSha());
        }

        // Remove findings before deleting older review rows to respect the foreign key.
        for (int i = 1; i < existingReviews.size(); i++) {
            CodeReview oldReview = existingReviews.get(i);
            codeFindingRepository.deleteByCodeReview_Id(oldReview.getId());
            codeReviewRepository.delete(oldReview);
        }

        return codeReviewRepository.save(latest);
    }

    public List<CodeReview> getAllReviews() {
        return codeReviewRepository.findAll();
    }

    public CodeReview getReviewById(Long id) {
        return codeReviewRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Code review not found"));
    }

    @Transactional
    public void deleteReview(Long id) {
        if (!codeReviewRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Code review not found");
        }
        codeFindingRepository.deleteByCodeReview_Id(id);
        codeReviewRepository.deleteById(id);
    }
}
