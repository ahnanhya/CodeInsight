
package com.codelens.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codelens.backend.entity.CodeReview;

public interface CodeReviewRepository extends JpaRepository<CodeReview, Long> {

    List<CodeReview> findAllByOrderByCreatedAtDescIdDesc();

    List<CodeReview> findByStatusIgnoreCaseAndQualityScoreIsNotNullOrderByCreatedAtAsc(
            String status);

    List<CodeReview> findByStatusIgnoreCaseAndQualityScoreIsNotNullAndRepositoryNameIgnoreCaseOrderByCreatedAtAsc(
            String status,
            String repositoryName);

    Optional<CodeReview> findFirstByRepositoryNameIgnoreCaseAndPullRequestNumber(
            String repositoryName,
            Integer pullRequestNumber);

    List<CodeReview> findAllByRepositoryNameIgnoreCaseAndPullRequestNumberOrderByCreatedAtDescIdDesc(
            String repositoryName,
            Integer pullRequestNumber);

    Optional<CodeReview> findFirstByRepositoryNameIgnoreCaseAndPullRequestNumberOrderByCreatedAtDescIdDesc(
            String repositoryName,
            Integer pullRequestNumber);

    Optional<CodeReview> findFirstByRepositoryNameIgnoreCaseAndPullRequestNumberIsNullAndStatusIgnoreCaseOrderByCreatedAtDescIdDesc(
            String repositoryName,
            String status);

    Optional<CodeReview> findFirstByRepositoryNameIgnoreCaseAndStatusIgnoreCaseAndPullRequestNumberIsNullOrderByCreatedAtDescIdDesc(
            String repositoryName,
            String status);

    List<CodeReview> findAllByRepositoryNameIgnoreCaseAndStatusIgnoreCaseAndPullRequestNumberIsNullOrderByCreatedAtDescIdDesc(
            String repositoryName,
            String status);
}
