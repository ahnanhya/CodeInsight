package com.codelens.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.codelens.backend.entity.CodeReview;

public interface CodeReviewRepository extends JpaRepository<CodeReview, Long> {

    List<CodeReview> findByStatusIgnoreCaseAndQualityScoreIsNotNullOrderByCreatedAtAsc(String status);

    List<CodeReview> findByStatusIgnoreCaseAndQualityScoreIsNotNullAndRepositoryNameIgnoreCaseOrderByCreatedAtAsc(
            String status, String repositoryName);

    Optional<CodeReview> findFirstByRepositoryNameIgnoreCaseAndPullRequestNumber(
            String repositoryName, Integer pullRequestNumber);

    List<CodeReview> findAllByRepositoryNameIgnoreCaseAndPullRequestNumberOrderByCreatedAtDesc(
            String repositoryName, Integer pullRequestNumber);

    Optional<CodeReview> findFirstByRepositoryNameIgnoreCaseAndPullRequestNumberOrderByCreatedAtDesc(
            String repositoryName, Integer pullRequestNumber);
}
