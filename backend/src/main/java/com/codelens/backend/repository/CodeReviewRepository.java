// It allows CodeLens to save, find, update and delete code review records
// in MySQL without you manually writing SQL queries.

package com.codelens.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codelens.backend.entity.CodeReview;

public interface CodeReviewRepository extends JpaRepository<CodeReview, Long> {
}
