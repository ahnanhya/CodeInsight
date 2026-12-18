package com.codelens.backend.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.codelens.backend.entity.CodeFinding;

public interface CodeFindingRepository extends JpaRepository<CodeFinding, Long> {

    List<CodeFinding> findByCodeReviewId(Long codeReviewId);

    boolean existsByCodeReview_IdAndIssueTypeAndFileNameAndLineNumberAndDescription(
            Long reviewId, String issueType, String fileName, Integer lineNumber, String description);

    long countByIssueType(String issueType);
    long countBySeverity(String severity);
    void deleteByCodeReview_Id(Long reviewId);
}
