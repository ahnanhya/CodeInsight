package com.codelens.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codelens.backend.entity.CodeFinding;

public interface CodeFindingRepository extends JpaRepository<CodeFinding, Long> {

    List<CodeFinding> findByCodeReviewId(Long codeReviewId);

    boolean existsByCodeReview_IdAndIssueTypeAndFileNameAndLineNumberAndDescription(
            Long reviewId, String issueType, String fileName, Integer lineNumber, String description);

    long countByIssueType(String issueType);

    long countBySeverity(String severity);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from CodeFinding finding where finding.codeReview.id = :reviewId")
    void deleteByCodeReview_Id(@Param("reviewId") Long reviewId);
}
