package com.fintrack;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.fintrack.entity.Account;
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
import org.junit.jupiter.params.provider.EnumSource;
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
class PostgreSqlTransactionIntegrationIT {

	private static final LocalDate BUSINESS_DATE = LocalDate.of(2099, 12, 31);
	private static final BigDecimal OPENING_BALANCE = new BigDecimal("125.50");

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Flyway flyway;

	@Test
	void flywayAppliedAllFourMigrationsAndCreatedTransactions() {
		assertThat(flyway.info().applied()).extracting(migration -> migration.getScript()).contains(
				"V1__create_users_table.sql", "V2__create_accounts_table.sql",
				"V3__create_categories_table.sql", "V4__create_transactions_table.sql");
		assertThat(jdbc.queryForObject("SELECT to_regclass('public.transactions') IS NOT NULL", Boolean.class)).isTrue();
	}

	@Test
	@Transactional
	void persistsIncomeAndExpensesWithoutChangingOpeningBalance() {
		var ledger = createLedger();
		var income = new Transaction(ledger.user(), ledger.account(), ledger.income(), TransactionType.INCOME,
				new BigDecimal("99999999999999999.99"), " \t Project income ", BUSINESS_DATE);
		var expense = new Transaction(ledger.user(), ledger.account(), ledger.expense(), TransactionType.EXPENSE,
				new BigDecimal("12.34"), " \t\n", BUSINESS_DATE.minusDays(1));
		Instant before = Instant.now().minusSeconds(5);
		entityManager.persist(income);
		entityManager.persist(expense);
		entityManager.flush();

		assertThat(new UUID[] {income.getId(), expense.getId()}).doesNotContainNull().doesNotHaveDuplicates();
		assertThat(income.getCreatedAt()).isBetween(before, Instant.now().plusSeconds(5));
		assertThat(expense.getCreatedAt()).isBetween(before, Instant.now().plusSeconds(5));
		entityManager.clear();

		var savedIncome = entityManager.find(Transaction.class, income.getId());
		var persistence = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
		for (String relationship : new String[] {"user", "account", "category"}) {
			assertThat(persistence.isLoaded(savedIncome, relationship)).as(relationship).isFalse();
		}
		assertThat(savedIncome.getUser().getId()).isEqualTo(ledger.user().getId());
		assertThat(savedIncome.getAccount().getId()).isEqualTo(ledger.account().getId());
		assertThat(savedIncome.getCategory().getId()).isEqualTo(ledger.income().getId());
		assertThat(savedIncome.getType()).isEqualTo(TransactionType.INCOME);
		assertThat(savedIncome.getAmount()).isEqualTo(income.getAmount());
		assertThat(savedIncome.getTransactionDate()).isEqualTo(BUSINESS_DATE);
		assertThat(savedIncome.getCreatedAt()).isEqualTo(income.getCreatedAt());
		assertThat(savedIncome.getDescription()).isEqualTo("Project income");

		var savedExpense = entityManager.find(Transaction.class, expense.getId());
		assertThat(savedExpense.getUser().getId()).isEqualTo(ledger.user().getId());
		assertThat(savedExpense.getAccount().getId()).isEqualTo(ledger.account().getId());
		assertThat(savedExpense.getCategory().getId()).isEqualTo(ledger.expense().getId());
		assertThat(savedExpense.getType()).isEqualTo(TransactionType.EXPENSE);
		assertThat(savedExpense.getAmount()).isEqualTo(new BigDecimal("12.34"));
		assertThat(savedExpense.getTransactionDate()).isEqualTo(BUSINESS_DATE.minusDays(1));
		assertThat(savedExpense.getCreatedAt()).isEqualTo(expense.getCreatedAt());
		assertThat(savedExpense.getDescription()).isNull();
		assertThat(entityManager.find(Account.class, ledger.account().getId()).getOpeningBalance())
				.isEqualTo(OPENING_BALANCE);
	}

	@ParameterizedTest(name = "enforces {0}")
	@CsvSource(value = {
			"ck_transactions_type_allowed | OTHER | 10.00 | NULL",
			"ck_transactions_amount_positive | INCOME | 0.00 | NULL",
			"ck_transactions_amount_positive | INCOME | -2.50 | NULL",
			"ck_transactions_amount_positive | INCOME | NaN | NULL",
			"ck_transactions_description_normalized | INCOME | 10.00 | ' '"
	}, delimiter = '|', nullValues = "NULL")
	@Transactional
	void databaseEnforcesTypeAmountAndDescriptionChecks(String constraint, String type, String amount, String description) {
		var ledger = createLedger();

		assertPostgresConstraint(() -> insert(ledger.user().getId(), ledger.account().getId(), ledger.income().getId(),
				type, amount, description), constraint);
	}

	@ParameterizedTest
	@ValueSource(strings = {"user_id", "account_id", "category_id"})
	@Transactional
	void databaseRejectsMissingRelationships(String column) {
		var ledger = createLedger();

		assertThatThrownBy(() -> insert(
				column.equals("user_id") ? null : ledger.user().getId(),
				column.equals("account_id") ? null : ledger.account().getId(),
				column.equals("category_id") ? null : ledger.income().getId(), "INCOME", "10.00", null))
				.rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23502");
					assertThat(error.getServerErrorMessage().getColumn()).isEqualTo(column);
				});
	}

	@ParameterizedTest
	@CsvSource({"user_id, fk_transactions_user", "account_id, fk_transactions_account_owner",
			"category_id, fk_transactions_category_owner_type"})
	@Transactional
	void databaseRejectsNonexistentReferences(String column, String constraint) {
		var ledger = createLedger();
		var absent = UUID.randomUUID();

		assertPostgresConstraint(() -> insert(
				column.equals("user_id") ? absent : ledger.user().getId(),
				column.equals("account_id") ? absent : ledger.account().getId(),
				column.equals("category_id") ? absent : ledger.income().getId(), "INCOME", "10.00", null), constraint);
	}

	@ParameterizedTest
	@CsvSource({"account, fk_transactions_account_owner", "category, fk_transactions_category_owner_type"})
	@Transactional
	void databaseRejectsCrossOwnerReferences(String reference, String constraint) {
		var ledger = createLedger();
		var other = createLedger();

		assertPostgresConstraint(() -> insert(ledger.user().getId(),
				reference.equals("account") ? other.account().getId() : ledger.account().getId(),
				reference.equals("category") ? other.income().getId() : ledger.income().getId(),
				"INCOME", "10.00", null), constraint);
	}

	@ParameterizedTest
	@EnumSource(TransactionType.class)
	@Transactional
	void databaseRejectsOppositeCategoryType(TransactionType type) {
		var ledger = createLedger();
		var incompatible = type == TransactionType.INCOME ? ledger.expense() : ledger.income();

		assertPostgresConstraint(() -> insert(ledger.user().getId(), ledger.account().getId(), incompatible.getId(),
				type.name(), "10.00", null), "fk_transactions_category_owner_type");
	}

	@ParameterizedTest
	@ValueSource(strings = {"account", "category", "category type"})
	@Transactional
	void databaseProtectsReferencedHistory(String operation) {
		var ledger = createLedger();
		insert(ledger.user().getId(), ledger.account().getId(), ledger.income().getId(), "INCOME", "10.00", null);

		switch (operation) {
			case "account" -> assertPostgresConstraint(
					() -> jdbc.update("DELETE FROM accounts WHERE id = ?", ledger.account().getId()),
					"fk_transactions_account_owner");
			case "category" -> assertPostgresConstraint(
					() -> jdbc.update("DELETE FROM categories WHERE id = ?", ledger.income().getId()),
					"fk_transactions_category_owner_type");
			case "category type" -> assertPostgresConstraint(
					() -> jdbc.update("UPDATE categories SET type = 'EXPENSE' WHERE id = ?", ledger.income().getId()),
					"fk_transactions_category_owner_type");
			default -> throw new IllegalArgumentException("Unknown history protection check: " + operation);
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"1.001", "100000000000000000.00"})
	@Transactional
	void jpaRejectsExcessScaleAndPrecisionBeforeWriting(String amount) {
		var ledger = createLedger();
		var transaction = new Transaction(ledger.user(), ledger.account(), ledger.income(), TransactionType.INCOME,
				new BigDecimal(amount), null, BUSINESS_DATE);

		assertThatThrownBy(() -> {
			entityManager.persist(transaction);
			entityManager.flush();
		}).isInstanceOfSatisfying(ConstraintViolationException.class, error ->
				assertThat(error.getConstraintViolations())
						.extracting(violation -> violation.getPropertyPath().toString()).containsOnly("amount"));
	}

	private Ledger createLedger() {
		var user = new User("Synthetic Owner", UUID.randomUUID() + "@example.test", "synthetic-encoded-password-fixture");
		var account = new Account(user, "Checking", AccountType.BANK, OPENING_BALANCE);
		var income = new Category(user, "Income", TransactionType.INCOME);
		var expense = new Category(user, "Expenses", TransactionType.EXPENSE);
		entityManager.persist(user);
		entityManager.persist(account);
		entityManager.persist(income);
		entityManager.persist(expense);
		entityManager.flush();
		return new Ledger(user, account, income, expense);
	}

	private void insert(UUID user, UUID account, UUID category, String type, String amount, String description) {
		jdbc.update("""
				INSERT INTO transactions (id, user_id, account_id, category_id, type, amount, description, transaction_date)
				VALUES (?, ?, ?, ?, ?, CAST(? AS NUMERIC), ?, ?)
				""", UUID.randomUUID(), user, account, category, type, amount, description, BUSINESS_DATE);
	}

	private static void assertPostgresConstraint(ThrowingCallable write, String constraint) {
		assertThatThrownBy(write).rootCause().isInstanceOfSatisfying(PSQLException.class,
				error -> assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint));
	}

	private record Ledger(User user, Account account, Category income, Category expense) {
	}
}
