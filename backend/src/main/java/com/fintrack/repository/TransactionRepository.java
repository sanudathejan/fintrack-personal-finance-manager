package com.fintrack.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.Transaction;
import com.fintrack.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

	interface AccountNet {
		UUID getAccountId();
		BigDecimal getNet();
	}

	interface MonthTotal {
		int getBusinessYear();
		int getBusinessMonth();
		TransactionType getType();
		BigDecimal getAmount();
	}

	interface CategoryTotal {
		UUID getCategoryId();
		String getCategoryName();
		BigDecimal getAmount();
	}

	interface CategoryMonthTotal {
		UUID getCategoryId();
		int getBusinessYear();
		int getBusinessMonth();
		BigDecimal getAmount();
	}

	@Query("""
			select t.account.id as accountId, sum(case when t.type = :income then t.amount else -t.amount end) as net
			from Transaction t where t.user.id = :owner group by t.account.id
			""")
	java.util.List<AccountNet> netByAccount(UUID owner, TransactionType income);

	@Query("""
			select year(t.transactionDate) as businessYear, month(t.transactionDate) as businessMonth,
			       t.type as type, sum(t.amount) as amount
			from Transaction t where t.user.id = :owner and t.transactionDate >= :start and t.transactionDate < :end
			group by year(t.transactionDate), month(t.transactionDate), t.type
			""")
	java.util.List<MonthTotal> monthlyTotals(UUID owner, LocalDate start, LocalDate end);

	@Query("""
			select t.category.id as categoryId, t.category.name as categoryName, sum(t.amount) as amount
			from Transaction t where t.user.id = :owner and t.type = :type
			  and t.transactionDate >= :start and t.transactionDate < :end
			group by t.category.id, t.category.name order by sum(t.amount) desc, t.category.id
			""")
	java.util.List<CategoryTotal> categoryTotals(UUID owner, TransactionType type, LocalDate start, LocalDate end);

	@Query("""
			select t.category.id as categoryId, year(t.transactionDate) as businessYear,
			       month(t.transactionDate) as businessMonth, sum(t.amount) as amount
			from Transaction t where t.user.id = :owner and t.type = :type
			  and t.transactionDate >= :start and t.transactionDate < :end
			group by t.category.id, year(t.transactionDate), month(t.transactionDate)
			""")
	java.util.List<CategoryMonthTotal> categoryMonthTotals(UUID owner, TransactionType type, LocalDate start, LocalDate end);

	Optional<Transaction> findByIdAndUser_Id(UUID id, UUID ownerId);

	@EntityGraph(attributePaths = {"account", "category"})
	@Query("""
			select t from Transaction t where t.user.id = :owner
			  and t.transactionDate >= :start and t.transactionDate < :end
			order by t.transactionDate desc, t.id desc
			""")
	java.util.List<Transaction> reportRows(UUID owner, LocalDate start, LocalDate end, Pageable limit);

	boolean existsByUser_IdAndAccount_Id(UUID ownerId, UUID accountId);

	boolean existsByUser_IdAndCategory_Id(UUID ownerId, UUID categoryId);

	@Query("""
			select t from Transaction t where t.user.id = :owner
			  and t.account.id = coalesce(:account, t.account.id)
			  and t.category.id = coalesce(:category, t.category.id)
			  and t.type = coalesce(:type, t.type)
			  and t.transactionDate >= coalesce(:start, t.transactionDate)
			  and (cast(:end as LocalDate) is null or t.transactionDate < :end)
			  and locate(lower(:search), lower(coalesce(t.description, ''))) > 0
			""")
	Page<Transaction> searchHistory(UUID owner, UUID account, UUID category, TransactionType type,
			LocalDate start, LocalDate end, String search, Pageable pageable);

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
