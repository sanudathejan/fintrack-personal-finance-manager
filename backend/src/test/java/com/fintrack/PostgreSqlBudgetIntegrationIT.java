package com.fintrack;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.fintrack.entity.Account;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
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
class PostgreSqlBudgetIntegrationIT {

	private static final LocalDate MONTH = LocalDate.of(2024, 2, 1);
	private static final BigDecimal LIMIT = new BigDecimal("25.50");
	private static final BigDecimal OPENING_BALANCE = new BigDecimal("125.50");

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Flyway flyway;

	@Test
	void flywayAppliedMigrationsAndCreatedBudgets() {
		assertThat(flyway.info().applied()).extracting(migration -> migration.getScript()).contains(
				"V1__create_users_table.sql", "V2__create_accounts_table.sql", "V3__create_categories_table.sql",
				"V4__create_transactions_table.sql", "V5__create_budgets_table.sql");
		assertThat(jdbc.queryForObject("SELECT to_regclass('public.budgets') IS NOT NULL", Boolean.class)).isTrue();
	}

	@Test
	void roundTripsExactBudgetWithLazyRelationshipsAndNormalizedMonth() {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		var amount = new BigDecimal("99999999999999999.99");
		var budget = new Budget(owner, category, amount, MONTH.withDayOfMonth(29));
		entityManager.persist(budget);
		entityManager.flush();
		assertThat(budget.getId()).isNotNull();
		entityManager.clear();

		var saved = entityManager.find(Budget.class, budget.getId());
		var persistence = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
		assertThat(persistence.isLoaded(saved, "user")).isFalse();
		assertThat(persistence.isLoaded(saved, "category")).isFalse();
		assertThat(saved.getUser().getId()).isEqualTo(owner.getId());
		assertThat(saved.getCategory().getId()).isEqualTo(category.getId());
		assertThat(saved.getAmount()).isEqualTo(amount);
		assertThat(saved.getMonth()).isEqualTo(MONTH);
		assertThat(jdbc.queryForObject("SELECT category_type FROM budgets WHERE id = ?", String.class, saved.getId()))
				.isEqualTo("EXPENSE");
	}

	@Test
	void allowsOtherCategoriesMonthsAndOwners() {
		var owner = createOwner();
		var otherOwner = createOwner();
		var groceries = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		var transport = createCategory(owner, "Transport", TransactionType.EXPENSE);
		var otherGroceries = createCategory(otherOwner, "Groceries", TransactionType.EXPENSE);

		var first = new Budget(owner, groceries, LIMIT, MONTH);
		var otherCategory = new Budget(owner, transport, LIMIT, MONTH);
		var otherMonth = new Budget(owner, groceries, LIMIT, MONTH.plusMonths(1));
		var otherUser = new Budget(otherOwner, otherGroceries, LIMIT, MONTH);
		entityManager.persist(first);
		entityManager.persist(otherCategory);
		entityManager.persist(otherMonth);
		entityManager.persist(otherUser);
		entityManager.flush();

		assertThat(new UUID[] {first.getId(), otherCategory.getId(), otherMonth.getId(), otherUser.getId()})
				.doesNotContainNull().doesNotHaveDuplicates();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM budgets WHERE user_id IN (?, ?)",
				Integer.class, owner.getId(), otherOwner.getId())).isEqualTo(4);
	}

	@Test
	void rejectsDuplicateMonthlyBudgets() {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		insert(owner.getId(), category.getId(), "25.50", MONTH.toString());

		assertConstraint(() -> insert(owner.getId(), category.getId(), "30.00", MONTH.toString()),
				"23505", "uq_budgets_user_category_month");
	}

	@ParameterizedTest
	@ValueSource(strings = {"2024-02-29", "infinity", "-infinity"})
	void rejectsNoncanonicalMonths(String date) {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		insert(owner.getId(), category.getId(), "25.50", MONTH.toString());

		assertConstraint(() -> insert(owner.getId(), category.getId(), "30.00", date),
				"23514", "ck_budgets_month_start");
	}

	@ParameterizedTest
	@ValueSource(strings = {"user_id", "category_id", "amount", "month"})
	void rejectsMissingRequiredColumns(String column) {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);

		assertThatThrownBy(() -> insert(column.equals("user_id") ? null : owner.getId(),
				column.equals("category_id") ? null : category.getId(),
				column.equals("amount") ? null : "25.50", column.equals("month") ? null : MONTH.toString()))
				.rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23502");
					assertThat(error.getServerErrorMessage().getColumn()).isEqualTo(column);
				});
	}

	@ParameterizedTest
	@ValueSource(strings = {"absent owner", "absent category", "another owner", "income category"})
	void rejectsInvalidCategoryReferences(String reference) {
		var owner = createOwner();
		var expense = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		UUID userId = switch (reference) {
			case "absent owner" -> UUID.randomUUID();
			case "another owner" -> createOwner().getId();
			default -> owner.getId();
		};
		UUID categoryId = switch (reference) {
			case "absent category" -> UUID.randomUUID();
			case "income category" -> createCategory(owner, "Salary", TransactionType.INCOME).getId();
			default -> expense.getId();
		};

		assertConstraint(() -> insert(userId, categoryId, "25.50", MONTH.toString()),
				"23503", "fk_budgets_category_owner_type");
	}

	@Test
	void cannotChangeInternalDiscriminatorToIncome() {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		UUID id = insert(owner.getId(), category.getId(), "25.50", MONTH.toString());

		assertConstraint(() -> jdbc.update("UPDATE budgets SET category_type = 'INCOME' WHERE id = ?", id),
				"23514", "ck_budgets_category_type_expense");
	}

	@ParameterizedTest
	@ValueSource(strings = {"0.00", "-0.01", "NaN"})
	void rejectsInvalidAmounts(String amount) {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);

		assertConstraint(() -> insert(owner.getId(), category.getId(), amount, MONTH.toString()),
				"23514", "ck_budgets_amount_positive");
	}

	@ParameterizedTest
	@ValueSource(strings = {"1.001", "100000000000000000.00"})
	void rejectsInvalidPrecisionBeforeWriting(String amount) {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		entityManager.persist(new Budget(owner, category, new BigDecimal(amount), MONTH));

		assertThatThrownBy(entityManager::flush).isInstanceOfSatisfying(ConstraintViolationException.class,
				error -> assertThat(error.getConstraintViolations())
						.extracting(violation -> violation.getPropertyPath().toString()).containsOnly("amount"));
	}

	@ParameterizedTest
	@CsvSource({
			"DELETE FROM categories WHERE id = ?, fk_budgets_category_owner_type",
			"DELETE FROM users WHERE id = ?, fk_categories_user",
			"UPDATE categories SET type = 'INCOME' WHERE id = ?, fk_budgets_category_owner_type"
	})
	void protectsReferencedFinancialHistory(String statement, String constraint) {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		insert(owner.getId(), category.getId(), "25.50", MONTH.toString());
		UUID id = constraint.equals("fk_categories_user") ? owner.getId() : category.getId();

		assertConstraint(() -> jdbc.update(statement, id), "23503", constraint);
	}

	@Test
	void preservesOpeningBalanceAndTransactionsAndAllowsOverspending() {
		var owner = createOwner();
		var category = createCategory(owner, "Groceries", TransactionType.EXPENSE);
		var account = new Account(owner, "Daily account", AccountType.BANK, OPENING_BALANCE);
		entityManager.persist(account);
		var beforeBudget = new Transaction(owner, account, category, TransactionType.EXPENSE,
				new BigDecimal("10.00"), null, MONTH);
		entityManager.persist(beforeBudget);
		entityManager.flush();
		UUID transactionId = beforeBudget.getId();
		UUID accountId = account.getId();

		entityManager.persist(new Budget(owner, category, LIMIT, MONTH));
		entityManager.flush();
		entityManager.clear();

		var existing = entityManager.find(Transaction.class, transactionId);
		assertThat(existing.getAmount()).isEqualTo(new BigDecimal("10.00"));
		assertThat(existing.getTransactionDate()).isEqualTo(MONTH);
		assertThat(existing.getType()).isEqualTo(TransactionType.EXPENSE);
		assertThat(existing.getAccount().getId()).isEqualTo(accountId);
		assertThat(existing.getCategory().getId()).isEqualTo(category.getId());
		var savedAccount = entityManager.find(Account.class, accountId);
		assertThat(savedAccount.getOpeningBalance()).isEqualTo(OPENING_BALANCE);

		var overBudget = new Transaction(entityManager.getReference(User.class, owner.getId()), savedAccount,
				entityManager.getReference(Category.class, category.getId()), TransactionType.EXPENSE,
				new BigDecimal("30.00"), null, MONTH.plusDays(1));
		entityManager.persist(overBudget);
		entityManager.flush();
		entityManager.clear();

		assertThat(entityManager.find(Transaction.class, overBudget.getId()).getAmount()).isGreaterThan(LIMIT);
		assertThat(entityManager.find(Account.class, accountId).getOpeningBalance()).isEqualTo(OPENING_BALANCE);
	}

	private User createOwner() {
		var owner = new User("Synthetic budget owner", UUID.randomUUID() + "@example.test",
				"synthetic-encoded-password-fixture");
		entityManager.persist(owner);
		return owner;
	}

	private Category createCategory(User owner, String name, TransactionType type) {
		var category = new Category(owner, name, type);
		entityManager.persist(category);
		entityManager.flush();
		return category;
	}

	private UUID insert(UUID owner, UUID category, String amount, String month) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO budgets (id, user_id, category_id, amount, month)
				VALUES (?, ?, ?, CAST(? AS NUMERIC), CAST(? AS DATE))
				""", id, owner, category, amount, month);
		return id;
	}

	private static void assertConstraint(ThrowingCallable write, String state, String constraint) {
		assertThatThrownBy(write).rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
			assertThat(error.getSQLState()).isEqualTo(state);
			assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
		});
	}
}
