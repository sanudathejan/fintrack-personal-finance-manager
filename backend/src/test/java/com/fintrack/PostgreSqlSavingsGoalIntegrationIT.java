package com.fintrack;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.fintrack.entity.Account;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.SavingsGoal;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.validation.ConstraintViolationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Transactional
class PostgreSqlSavingsGoalIntegrationIT {

	private static final LocalDate LEAP_DAY = LocalDate.of(2000, 2, 29);
	private static final BigDecimal TARGET = new BigDecimal("125.50");
	private static final String GOAL_NAME = "Emergency fund";

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Flyway flyway;

	@Test
	void flywayAppliedMigrationsAndCreatedSavingsGoals() {
		assertThat(flyway.info().applied()).extracting(migration -> migration.getScript()).contains(
				"V1__create_users_table.sql", "V2__create_accounts_table.sql", "V3__create_categories_table.sql",
				"V4__create_transactions_table.sql", "V5__create_budgets_table.sql",
				"V6__create_savings_goals_table.sql");
		assertThat(jdbc.queryForObject("SELECT to_regclass('public.savings_goals') IS NOT NULL", Boolean.class)).isTrue();
	}

	@Test
	void roundTripsGoalsWithExactTargetsOptionalDeadlinesAndLazyOwnership() {
		Instant before = Instant.now().minusSeconds(5);
		var owner = createOwner();
		var otherOwner = createOwner();
		var maximum = new BigDecimal("99999999999999999.99");
		var historical = new SavingsGoal(owner, " \t" + GOAL_NAME + "\n", maximum, LEAP_DAY);
		var undated = new SavingsGoal(owner, GOAL_NAME, TARGET, null);
		var futureDate = LocalDate.of(2099, 12, 31);
		var independent = new SavingsGoal(otherOwner, GOAL_NAME, new BigDecimal("0.01"), futureDate);
		entityManager.persist(historical);
		entityManager.persist(undated);
		entityManager.persist(independent);
		entityManager.flush();
		entityManager.clear();

		assertThat(new UUID[] {historical.getId(), undated.getId(), independent.getId()})
				.doesNotContainNull().doesNotHaveDuplicates();
		var saved = entityManager.find(SavingsGoal.class, historical.getId());
		var persistence = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
		assertThat(persistence.isLoaded(saved, "user")).isFalse();
		assertThat(saved.getUser().getId()).isEqualTo(owner.getId());
		assertThat(saved.getName()).isEqualTo(GOAL_NAME);
		assertThat(saved.getTargetAmount()).isEqualTo(maximum);
		assertThat(saved.getDeadline()).isEqualTo(LEAP_DAY);
		assertThat(saved.getCreatedAt()).isEqualTo(historical.getCreatedAt());
		assertThat(saved.getCreatedAt()).isBetween(before, Instant.now().plusSeconds(5));
		var savedUndated = entityManager.find(SavingsGoal.class, undated.getId());
		assertThat(savedUndated.getUser().getId()).isEqualTo(owner.getId());
		assertThat(savedUndated.getName()).isEqualTo(GOAL_NAME);
		assertThat(savedUndated.getDeadline()).isNull();
		assertThat(savedUndated.getTargetAmount()).isEqualTo(TARGET);
		var savedIndependent = entityManager.find(SavingsGoal.class, independent.getId());
		assertThat(savedIndependent.getUser().getId()).isEqualTo(otherOwner.getId());
		assertThat(savedIndependent.getDeadline()).isEqualTo(futureDate);
		assertThat(savedIndependent.getTargetAmount()).isEqualTo(new BigDecimal("0.01"));
	}

	@Test
	void suppliesCreationTimestampForDirectSql() {
		Instant before = Instant.now().minusSeconds(5);
		var owner = createOwner();
		UUID id = insert(owner.getId(), GOAL_NAME, "125.50");
		var timestamp = jdbc.queryForObject("SELECT created_at FROM savings_goals WHERE id = ?",
				(rs, row) -> rs.getObject("created_at", OffsetDateTime.class), id);

		assertThat(timestamp.toInstant()).isBetween(before, Instant.now().plusSeconds(5));
	}

	@ParameterizedTest
	@ValueSource(strings = {"user_id", "name", "target_amount"})
	void rejectsMissingRequiredColumns(String column) {
		var owner = createOwner();

		assertThatThrownBy(() -> insert(column.equals("user_id") ? null : owner.getId(),
				column.equals("name") ? null : GOAL_NAME, column.equals("target_amount") ? null : "125.50"))
				.rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23502");
					assertThat(error.getServerErrorMessage().getColumn()).isEqualTo(column);
				});
	}

	@Test
	void rejectsNonexistentOwner() {
		assertConstraint(() -> insert(UUID.randomUUID(), GOAL_NAME, "125.50"),
				"23503", "fk_savings_goals_user");
	}

	@ParameterizedTest
	@ValueSource(strings = {"", " \t\n", " Leading", "Trailing "})
	void rejectsBlankAndUntrimmedNames(String name) {
		var owner = createOwner();

		assertConstraint(() -> insert(owner.getId(), name, "125.50"),
				"23514", "ck_savings_goals_name_normalized");
	}

	@Test
	void rejectsOversizedName() {
		var owner = createOwner();

		assertThatThrownBy(() -> insert(owner.getId(), "a".repeat(121), "125.50"))
				.rootCause().isInstanceOfSatisfying(PSQLException.class,
						error -> assertThat(error.getSQLState()).isEqualTo("22001"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"0.00", "-0.01", "NaN"})
	void rejectsInvalidTargets(String amount) {
		var owner = createOwner();

		assertConstraint(() -> insert(owner.getId(), GOAL_NAME, amount),
				"23514", "ck_savings_goals_target_amount_positive");
	}

	@ParameterizedTest
	@ValueSource(strings = {"1.001", "100000000000000000.00"})
	void rejectsExcessPrecisionBeforeWriting(String amount) {
		var owner = createOwner();
		entityManager.persist(new SavingsGoal(owner, GOAL_NAME, new BigDecimal(amount), null));

		assertThatThrownBy(entityManager::flush).isInstanceOfSatisfying(ConstraintViolationException.class,
				error -> assertThat(error.getConstraintViolations())
						.extracting(violation -> violation.getPropertyPath().toString()).containsOnly("targetAmount"));
	}

	@Test
	void restrictsDeletionOfGoalOwner() {
		var owner = createOwner();
		insert(owner.getId(), GOAL_NAME, "125.50");

		assertConstraint(() -> jdbc.update("DELETE FROM users WHERE id = ?", owner.getId()),
				"23503", "fk_savings_goals_user");
	}

	@Test
	void creatingGoalLeavesExistingAccountTransactionAndBudgetUnchanged() {
		var owner = createOwner();
		var category = new Category(owner, "Groceries", TransactionType.EXPENSE);
		var account = new Account(owner, "Daily account", AccountType.BANK, new BigDecimal("125.50"));
		var date = LocalDate.of(2024, 2, 29);
		var expense = new Transaction(owner, account, category, TransactionType.EXPENSE,
				new BigDecimal("12.34"), null, date);
		var budget = new Budget(owner, category, new BigDecimal("38.25"), date);
		entityManager.persist(category);
		entityManager.persist(account);
		entityManager.persist(expense);
		entityManager.persist(budget);
		entityManager.flush();
		UUID ownerId = owner.getId();
		var balancesBefore = jdbc.queryForList("SELECT * FROM accounts WHERE user_id = ? ORDER BY id", ownerId);
		var transactionsBefore = jdbc.queryForList("SELECT * FROM transactions WHERE user_id = ? ORDER BY id", ownerId);
		var budgetsBefore = jdbc.queryForList("SELECT * FROM budgets WHERE user_id = ? ORDER BY id", ownerId);

		entityManager.persist(new SavingsGoal(owner, GOAL_NAME, TARGET, null));
		entityManager.flush();

		assertThat(jdbc.queryForList("SELECT * FROM accounts WHERE user_id = ? ORDER BY id", ownerId))
				.isEqualTo(balancesBefore);
		assertThat(jdbc.queryForList("SELECT * FROM transactions WHERE user_id = ? ORDER BY id", ownerId))
				.isEqualTo(transactionsBefore);
		assertThat(jdbc.queryForList("SELECT * FROM budgets WHERE user_id = ? ORDER BY id", ownerId))
				.isEqualTo(budgetsBefore);
	}

	private User createOwner() {
		var owner = new User("Synthetic savings owner", UUID.randomUUID() + "@example.test",
				"synthetic-encoded-password-fixture");
		entityManager.persist(owner);
		entityManager.flush();
		return owner;
	}

	private UUID insert(UUID owner, String name, String amount) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO savings_goals (id, user_id, name, target_amount)
				VALUES (?, ?, ?, CAST(? AS NUMERIC))
				""", id, owner, name, amount);
		return id;
	}

	private static void assertConstraint(ThrowingCallable write, String state, String constraint) {
		assertThatThrownBy(write).rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
			assertThat(error.getSQLState()).isEqualTo(state);
			assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
		});
	}
}
