package com.fintrack;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.fintrack.entity.Account;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.Theme;
import com.fintrack.enums.TransactionType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
class PostgreSqlDomainEnumIntegrationIT {

	private static final LocalDate DATE = LocalDate.of(2025, 2, 1);
	private static final Pattern CHECK_LITERAL = Pattern.compile("'([^']+)'");

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void storesAllCanonicalNamesAndReadsThemBackThroughJpa() {
		for (Theme theme : Theme.values()) {
			var user = persistUser(theme);
			entityManager.flush();
			entityManager.clear();

			assertThat(entityManager.find(User.class, user.getId()).getTheme()).isSameAs(theme);
			assertThat(readColumn("users", "theme", user.getId())).isEqualTo(theme.name());
		}

		var owner = persistUser(Theme.SYSTEM);
		var accounts = Arrays.stream(AccountType.values()).map(type -> {
			var account = new Account(owner, type.name(), type);
			entityManager.persist(account);
			return account;
		}).toList();
		var directions = Arrays.stream(TransactionType.values()).map(type -> {
			var category = new Category(owner, "General", type);
			entityManager.persist(category);
			var transaction = new Transaction(owner, accounts.getFirst(), category, type, BigDecimal.ONE, null, DATE);
			entityManager.persist(transaction);
			return transaction;
		}).toList();
		var expense = directions.stream().filter(row -> row.getType() == TransactionType.EXPENSE)
				.findFirst().orElseThrow();
		var budget = new Budget(owner, expense.getCategory(), BigDecimal.TEN, DATE);
		entityManager.persist(budget);
		entityManager.flush();
		entityManager.clear();

		for (var account : accounts) {
			assertThat(entityManager.find(Account.class, account.getId()).getType()).isSameAs(account.getType());
			assertThat(readColumn("accounts", "type", account.getId())).isEqualTo(account.getType().name());
		}
		for (var transaction : directions) {
			var saved = entityManager.find(Transaction.class, transaction.getId());
			UUID categoryId = transaction.getCategory().getId();
			assertThat(saved.getType()).isSameAs(transaction.getType());
			assertThat(saved.getCategory().getId()).isEqualTo(categoryId);
			assertThat(saved.getCategory().getType()).isSameAs(transaction.getType());
			assertThat(readColumn("categories", "type", categoryId)).isEqualTo(transaction.getType().name());
			assertThat(readColumn("transactions", "type", transaction.getId())).isEqualTo(transaction.getType().name());
		}
		assertThat(readColumn("budgets", "category_type", budget.getId())).isEqualTo(TransactionType.EXPENSE.name());
	}

	@Test
	void liveCheckLiteralsMatchJavaEnums() {
		assertCheckValues("users", "ck_users_theme_allowed", Theme.values());
		assertCheckValues("accounts", "ck_accounts_type_allowed", AccountType.values());
		assertCheckValues("categories", "ck_categories_type_allowed", TransactionType.values());
		assertCheckValues("transactions", "ck_transactions_type_allowed", TransactionType.values());
		assertCheckValues("budgets", "ck_budgets_category_type_expense", TransactionType.EXPENSE);
	}

	@ParameterizedTest(name = "{0}.{1} rejects {3}")
	@MethodSource("invalidColumnValues")
	void rejectsNoncanonicalOrMissingValues(String table, String column, String constraint, String value) {
		UUID id = persistLedger().get(table);
		String sql = "UPDATE " + table + " SET " + column + " = ? WHERE id = ?";

		assertThatThrownBy(() -> jdbc.update(sql, value, id)).rootCause().isInstanceOfSatisfying(
				PSQLException.class, error -> {
					if (value == null) {
						assertThat(error.getSQLState()).isEqualTo("23502");
						assertThat(error.getServerErrorMessage().getColumn()).isEqualTo(column);
					} else {
						assertThat(error.getSQLState()).isEqualTo("23514");
						assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
					}
				});
	}

	private static Stream<Arguments> invalidColumnValues() {
		return Stream.of(
				new EnumColumn("users", "theme", "ck_users_theme_allowed", "dark"),
				new EnumColumn("accounts", "type", "ck_accounts_type_allowed", "Bank"),
				new EnumColumn("categories", "type", "ck_categories_type_allowed", "income"),
				new EnumColumn("transactions", "type", "ck_transactions_type_allowed", "Expense"),
				new EnumColumn("budgets", "category_type", "ck_budgets_category_type_expense", "expense"))
				.flatMap(field -> Stream.of(field.noncanonical(), "UNKNOWN", "0", null)
						.map(value -> Arguments.of(field.table(), field.column(), field.constraint(), value)));
	}

	private Map<String, UUID> persistLedger() {
		var owner = persistUser(Theme.SYSTEM);
		var account = new Account(owner, "Checking", AccountType.BANK);
		var category = new Category(owner, "Groceries", TransactionType.EXPENSE);
		var transaction = new Transaction(owner, account, category, TransactionType.EXPENSE, BigDecimal.ONE, null, DATE);
		var budget = new Budget(owner, category, BigDecimal.TEN, DATE);
		entityManager.persist(account);
		entityManager.persist(category);
		entityManager.persist(transaction);
		entityManager.persist(budget);
		entityManager.flush();
		return Map.of("users", owner.getId(), "accounts", account.getId(), "categories", category.getId(),
				"transactions", transaction.getId(), "budgets", budget.getId());
	}

	private User persistUser(Theme theme) {
		var user = new User("Synthetic enum owner", UUID.randomUUID() + "@example.test", "synthetic-fixture", "LKR", theme);
		entityManager.persist(user);
		return user;
	}

	private String readColumn(String table, String column, UUID id) {
		return jdbc.queryForObject("SELECT " + column + " FROM " + table + " WHERE id = ?", String.class, id);
	}

	private void assertCheckValues(String table, String constraint, Enum<?>... expected) {
		String definition = jdbc.queryForObject("""
				SELECT pg_get_constraintdef(oid)
				FROM pg_constraint
				WHERE conrelid = CAST(? AS regclass) AND conname = ? AND contype = 'c'
				""", String.class, "public." + table, constraint);

		assertThat(CHECK_LITERAL.matcher(definition).results().map(match -> match.group(1)).toList())
				.containsExactlyInAnyOrderElementsOf(Arrays.stream(expected).map(Enum::name).toList());
	}

	private record EnumColumn(String table, String column, String constraint, String noncanonical) {
	}
}
