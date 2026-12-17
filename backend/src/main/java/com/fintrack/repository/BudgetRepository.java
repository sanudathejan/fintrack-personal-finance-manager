package com.fintrack.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

/** Month filters require the first calendar day of the month. */
public interface BudgetRepository extends JpaRepository<Budget, UUID> {

	boolean existsByUser_IdAndCategory_Id(UUID ownerId, UUID categoryId);

	Optional<Budget> findByIdAndUser_Id(UUID id, UUID ownerId);

	List<Budget> findAllByUser_IdOrderByMonthDescIdAsc(UUID ownerId);

	List<Budget> findAllByUser_IdAndMonthOrderByIdAsc(UUID ownerId, LocalDate month);

	Optional<Budget> findByUser_IdAndCategory_IdAndMonth(UUID ownerId, UUID categoryId, LocalDate month);

	boolean existsByUser_IdAndCategory_IdAndMonth(UUID ownerId, UUID categoryId, LocalDate month);
}
