package com.fintrack.repository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.SavingsContribution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavingsContributionRepository extends JpaRepository<SavingsContribution, UUID> {

	Optional<SavingsContribution> findByIdAndGoal_User_Id(UUID id, UUID ownerId);

	boolean existsByIdAndGoal_User_Id(UUID id, UUID ownerId);

	Page<SavingsContribution> findAllByGoal_IdAndGoal_User_IdOrderByContributionDateDescIdDesc(UUID goalId,
			UUID ownerId, Pageable pageable);

	@Query("""
			select coalesce(sum(c.amount), 0) from SavingsContribution c
			where c.goal.id = :goalId and c.goal.user.id = :ownerId
			""")
	BigDecimal sumByGoalAndOwner(@Param("goalId") UUID goalId, @Param("ownerId") UUID ownerId);
}
