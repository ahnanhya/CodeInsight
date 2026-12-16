package com.codelens.backend.repository;

import com.codelens.backend.entity.ConnectedRepository;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConnectedRepositoryRepository extends JpaRepository<ConnectedRepository, Long> {

    List<ConnectedRepository> findAllByUser_IdOrderByConnectedAtDesc(Long userId);

    Optional<ConnectedRepository> findByIdAndUser_Id(Long id, Long userId);

    boolean existsByUser_IdAndFullNameIgnoreCase(Long userId, String fullName);
}
