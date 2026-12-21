package com.codelens.backend.repository;
import com.codelens.backend.entity.GitCommitActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface GitCommitActivityRepository extends JpaRepository<GitCommitActivity,Long> {
 Optional<GitCommitActivity> findByCommitSha(String commitSha);
 Optional<GitCommitActivity> findFirstByRepositoryNameIgnoreCaseAndBranchNameOrderByPushedAtDescIdDesc(String repositoryName,String branchName);
 List<GitCommitActivity> findTop100ByRepositoryNameIgnoreCaseOrderByPushedAtDesc(String repositoryName);
 List<GitCommitActivity> findTop200ByOrderByPushedAtDescIdDesc();
 List<GitCommitActivity> findByRepositoryNameIgnoreCaseOrderByPushedAtDescIdDesc(String repositoryName);
}
