package com.codelens.backend.repository;

import com.codelens.backend.entity.RepositoryTrafficSnapshot;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositoryTrafficSnapshotRepository extends JpaRepository<RepositoryTrafficSnapshot, Long> {
    Optional<RepositoryTrafficSnapshot> findByRepository_IdAndMetricDate(Long repositoryId, LocalDate metricDate);
    List<RepositoryTrafficSnapshot> findAllByRepository_IdOrderByMetricDateAsc(Long repositoryId);
    void deleteAllByRepository_Id(Long repositoryId);
}
