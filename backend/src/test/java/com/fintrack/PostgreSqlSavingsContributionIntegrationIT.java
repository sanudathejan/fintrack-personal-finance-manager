package com.fintrack;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fintrack.entity.Account;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.SavingsContribution;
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
import org.junit.jupiter.params.provider.CsvSource;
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
class PostgreSqlSavingsContributionIntegrationIT {

	private static final LocalDate LEAP_DAY = LocalDate.of(2000, 2, 29);
	private static final BigDecimal TARGET = new BigDecimal("25.50");
	private static final BigDecimal CONTRIBUTION = new BigDecimal("1500.75");

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Flyway flyway;

	@Test
	void flywayAppliedMigrationsAndCreatedSavingsContributions() {
		assertThat(flyway.info().applied()).extracting(migration -> migration.getScript()).contains(
				"V1__create_users_table.sql", "V2__create_accounts_table.sql", "V3__create_categories_table.sql",
				"V4__create_transactions_table.sql", "V5__create_budgets_table.sql",
				"V6__create_savings_goals_table.sql", "V7__create_savings_contributions_table.sql");
		assertThat(jdbc.queryForObject("SELECT to_regclass('public.savings_contributions') IS NOT NULL", Boolean.class))
				.isTrue();
	}

	@Test
	void roundTripsPreciseContributionsAndAggregatesIdenticalPayments() {
		var owner = createOwner();
		var goal = createGoal(owner);
		var duplicateA = new SavingsContribution(goal, CONTRIBUTION, LEAP_DAY);
		var duplicateB = new SavingsContribution(goal, CONTRIBUTION, LEAP_DAY);
		var minimum = new SavingsContribution(goal, new BigDecimal("0.01"), LEAP_DAY.minusDays(1));
		var maximum = new SavingsContribution(goal, new BigDecimal("99999999999999999.99"), LEAP_DAY);
		var contributions = new SavingsContribution[] {duplicateA, duplicateB, minimum, maximum};
		for (var contribution : contributions) {
			entityManager.persist(contribution);
		}
		entityManager.flush();

		assertThat(new UUID[] {duplicateA.getId(), duplicateB.getId(), minimum.getId(), maximum.getId()})
				.doesNotContainNull().doesNotHaveDuplicates();
		var persistence = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
		for (var contribution : contributions) {
			entityManager.clear();
			var saved = entityManager.find(SavingsContribution.class, contribution.getId());
			assertThat(persistence.isLoaded(saved, "goal")).isFalse();
			assertThat(saved.getGoal().getId()).isEqualTo(goal.getId());
			assertThat(saved.getGoal().getUser().getId()).isEqualTo(owner.getId());
			assertThat(saved.getAmount()).isEqualTo(contribution.getAmount());
			assertThat(saved.getContributionDate()).isEqualTo(contribution.getContributionDate());
		}

		var total = jdbc.queryForObject("SELECT sum(amount) FROM savings_contributions WHERE goal_id = ?",
				BigDecimal.class, goal.getId());
		assertThat(total).isEqualByComparingTo("100000000000003001.50").isGreaterThan(TARGET);
	}

	@Test
	void keepsHistoriesIndependentAcrossGoalsAndOwners() {
		var owner = createOwner();
		var otherOwner = createOwner();
		var firstGoal = createGoal(owner);
		var secondGoal = createGoal(owner);
		var otherGoal = createGoal(otherOwner);
		UUID first = insert(firstGoal.getId(), "10.00", LEAP_DAY);
		UUID second = insert(secondGoal.getId(), "10.00", LEAP_DAY);
		UUID other = insert(otherGoal.getId(), "10.00", LEAP_DAY);

		assertThat(historyIds(firstGoal.getId(), owner.getId())).containsExactly(first);
		assertThat(historyIds(secondGoal.getId(), owner.getId())).containsExactly(second);
		assertThat(historyIds(otherGoal.getId(), otherOwner.getId())).containsExactly(other);
		assertThat(historyIds(firstGoal.getId(), otherOwner.getId())).isEmpty();
		assertThat(historyIds(otherGoal.getId(), owner.getId())).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {"goal_id", "amount", "contribution_date"})
	void rejectsMissingRequiredColumns(String column) {
		var goal = createGoal(createOwner());

		assertThatThrownBy(() -> insert(column.equals("goal_id") ? null : goal.getId(),
				column.equals("amount") ? null : "10.00", column.equals("contribution_date") ? null : LEAP_DAY))
				.rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23502");
					assertThat(error.getServerErrorMessage().getColumn()).isEqualTo(column);
				});
	}

	@Test
	void rejectsNonexistentGoals() {
		assertConstraint(() -> insert(UUID.randomUUID(), "10.00", LEAP_DAY),
				"23503", "fk_savings_contributions_goal");
	}

	@ParameterizedTest
	@ValueSource(strings = {"0.00", "-0.01", "NaN"})
	void rejectsInvalidAmounts(String amount) {
		var goal = createGoal(createOwner());

		assertConstraint(() -> insert(goal.getId(), amount, LEAP_DAY),
				"23514", "ck_savings_contributions_amount_positive");
	}

	@ParameterizedTest
	@ValueSource(strings = {"1.001", "100000000000000000.00"})
	void rejectsExcessPrecisionBeforeWriting(String amount) {
		var goal = createGoal(createOwner());
		entityManager.persist(new SavingsContribution(goal, new BigDecimal(amount), LEAP_DAY));

		assertThatThrownBy(entityManager::flush).isInstanceOfSatisfying(ConstraintViolationException.class,
				error -> assertThat(error.getConstraintViolations())
						.extracting(violation -> violation.getPropertyPath().toString()).containsOnly("amount"));
	}

	@ParameterizedTest
	@CsvSource({
			"DELETE FROM savings_goals WHERE id = ?, fk_savings_contributions_goal",
			"DELETE FROM users WHERE id = ?, fk_savings_goals_user"
	})
	void protectsContributionHistory(String statement, String constraint) {
		var owner = createOwner();
		var goal = createGoal(owner);
		insert(goal.getId(), "10.00", LEAP_DAY);
		UUID id = constraint.equals("fk_savings_goals_user") ? owner.getId() : goal.getId();

		assertConstraint(() -> jdbc.update(statement, id), "23503", constraint);
	}

	@Test
	void recordingContributionPreservesGoalAccountTransactionAndBudget() {
		var owner = createOwner();
		var goal = createGoal(owner);
		var category = new Category(owner, "Groceries", TransactionType.EXPENSE);
		var account = new Account(owner, "Daily account", AccountType.BANK, new BigDecimal("125.50"));
		entityManager.persist(category);
		entityManager.persist(account);
		entityManager.persist(new Transaction(owner, account, category, TransactionType.EXPENSE,
				new BigDecimal("12.34"), null, LEAP_DAY));
		entityManager.persist(new Budget(owner, category, new BigDecimal("38.25"), LEAP_DAY));
		entityManager.flush();
		var baseline = financialRows(owner.getId());

		entityManager.persist(new SavingsContribution(goal, CONTRIBUTION, LEAP_DAY));
		entityManager.flush();

		assertThat(financialRows(owner.getId())).isEqualTo(baseline);
	}

	private List<UUID> historyIds(UUID goal, UUID owner) {
		return jdbc.queryForList("""
				SELECT c.id FROM savings_contributions c
				JOIN savings_goals g ON g.id = c.goal_id
				WHERE c.goal_id = ? AND g.user_id = ?
				ORDER BY c.contribution_date DESC, c.id DESC
				""", UUID.class, goal, owner);
	}

	private List<List<Map<String, Object>>> financialRows(UUID owner) {
		return List.of(
				jdbc.queryForList("SELECT * FROM savings_goals WHERE user_id = ? ORDER BY id", owner),
				jdbc.queryForList("SELECT * FROM accounts WHERE user_id = ? ORDER BY id", owner),
				jdbc.queryForList("SELECT * FROM transactions WHERE user_id = ? ORDER BY id", owner),
				jdbc.queryForList("SELECT * FROM budgets WHERE user_id = ? ORDER BY id", owner));
	}

	private User createOwner() {
		var owner = new User("Synthetic contribution owner", UUID.randomUUID() + "@example.test",
				"synthetic-encoded-password-fixture");
		entityManager.persist(owner);
		return owner;
	}

	private SavingsGoal createGoal(User owner) {
		var goal = new SavingsGoal(owner, "Emergency fund", TARGET, LEAP_DAY.minusMonths(1));
		entityManager.persist(goal);
		entityManager.flush();
		return goal;
	}

	private UUID insert(UUID goal, String amount, LocalDate date) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO savings_contributions (id, goal_id, amount, contribution_date)
				VALUES (?, ?, CAST(? AS NUMERIC), ?)
				""", id, goal, amount, date);
		return id;
	}

	private static void assertConstraint(ThrowingCallable write, String state, String constraint) {
		assertThatThrownBy(write).rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
			assertThat(error.getSQLState()).isEqualTo(state);
			assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
		});
	}
}
