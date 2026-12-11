package com.fintrack.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.Transaction;
import com.fintrack.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

	Optional<Transaction> findByIdAndUser_Id(UUID id, UUID ownerId);

	/** Null filter values omit that filter. Dates use the interval [startDate, endDate). */
	@Query("""
			select t from Transaction t
			where t.user.id = :ownerId
			  and t.account.id = coalesce(:accountId, t.account.id)
			  and t.category.id = coalesce(:categoryId, t.category.id)
			  and t.type = coalesce(:type, t.type)
			  and t.transactionDate >= coalesce(:startDate, t.transactionDate)
			  and (cast(:endDate as LocalDate) is null or t.transactionDate < :endDate)
			order by t.transactionDate desc, t.id desc
			""")
	Page<Transaction> findHistory(@Param("ownerId") UUID ownerId, @Param("accountId") UUID accountId,
			@Param("categoryId") UUID categoryId, @Param("type") TransactionType type,
			@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate, Pageable pageable);

	@Query("""
			select coalesce(sum(t.amount), 0) from Transaction t
			where t.user.id = :ownerId and t.account.id = :accountId and t.type = :type
			""")
	BigDecimal sumByAccountAndType(@Param("ownerId") UUID ownerId, @Param("accountId") UUID accountId,
			@Param("type") TransactionType type);

	@Query("""
			select coalesce(sum(t.amount), 0) from Transaction t
			where t.user.id = :ownerId and t.category.id = :categoryId and t.type = :type
			  and t.transactionDate >= :startDate and t.transactionDate < :endDate
			""")
	BigDecimal sumByCategoryAndTypeInRange(@Param("ownerId") UUID ownerId, @Param("categoryId") UUID categoryId,
			@Param("type") TransactionType type, @Param("startDate") LocalDate startDate,
			@Param("endDate") LocalDate endDate);

	@Query("""
			select coalesce(sum(t.amount), 0) from Transaction t
			where t.user.id = :ownerId and t.type = :type
			  and t.transactionDate >= :startDate and t.transactionDate < :endDate
			""")
	BigDecimal sumByTypeInRange(@Param("ownerId") UUID ownerId, @Param("type") TransactionType type,
			@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);
}
