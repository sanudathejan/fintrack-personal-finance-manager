package com.fintrack.repository;

import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.SavingsGoal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, UUID> {

	Optional<SavingsGoal> findByIdAndUser_Id(UUID id, UUID ownerId);

	boolean existsByIdAndUser_Id(UUID id, UUID ownerId);

	Page<SavingsGoal> findAllByUser_IdOrderByCreatedAtDescIdDesc(UUID ownerId, Pageable pageable);
}
