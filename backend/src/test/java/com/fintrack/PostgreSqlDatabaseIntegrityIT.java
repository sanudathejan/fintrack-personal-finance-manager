package com.fintrack;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fintrack.entity.Account;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
class PostgreSqlDatabaseIntegrityIT {

	private static final LocalDate MONTH = LocalDate.of(2025, 1, 1);

	@PersistenceContext
	private EntityManager entityManager;
	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void retainsOwnerKeysAndRestrictiveCompositeReferences() {
		Map<String, String> definitions = jdbc.query("""
				SELECT conname, pg_get_constraintdef(oid) AS definition
				FROM pg_constraint WHERE connamespace = 'public'::regnamespace
				""", (rs, i) -> Map.entry(rs.getString("conname"), rs.getString("definition"))).stream()
				.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

		assertThat(definitions)
				.containsEntry("uq_accounts_user_id_id", "UNIQUE (user_id, id)")
				.containsEntry("uq_categories_user_id_id", "UNIQUE (user_id, id)")
				.containsEntry("uq_categories_user_id_id_type", "UNIQUE (user_id, id, type)")
				.containsEntry("uq_budgets_user_category_month", "UNIQUE (user_id, category_id, month)")
				.containsEntry("fk_transactions_account_owner",
						"FOREIGN KEY (user_id, account_id) REFERENCES accounts(user_id, id) ON DELETE RESTRICT")
				.containsEntry("fk_transactions_category_owner_type",
						"FOREIGN KEY (user_id, category_id, type) REFERENCES categories(user_id, id, type)"
								+ " ON UPDATE RESTRICT ON DELETE RESTRICT")
				.containsEntry("fk_budgets_category_owner_type",
						"FOREIGN KEY (user_id, category_id, category_type) REFERENCES categories(user_id, id, type)"
								+ " ON UPDATE RESTRICT ON DELETE RESTRICT")
				.containsEntry("fk_savings_goals_user", "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT")
				.containsEntry("fk_savings_contributions_goal",
						"FOREIGN KEY (goal_id) REFERENCES savings_goals(id) ON DELETE RESTRICT");
	}

	@Test
	void retainsHistoryOrderAndNormalizationIndexes() {
		Map<String, String> indexes = jdbc.query("""
				SELECT indexname, indexdef FROM pg_indexes WHERE schemaname = 'public'
				""", (rs, i) -> Map.entry(rs.getString("indexname"), rs.getString("indexdef"))).stream()
				.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

		assertIndex(indexes, "uq_accounts_user_name_normalized", true, "(user_id, lower((name)::text))");
		assertIndex(indexes, "uq_categories_user_type_name_normalized", true,
				"(user_id, type, lower((name)::text))");
		assertIndex(indexes, "ix_transactions_user_date_id", false, "(user_id, transaction_date DESC, id DESC)");
		assertIndex(indexes, "ix_transactions_user_account_date", false, "(user_id, account_id, transaction_date)");
		assertIndex(indexes, "ix_transactions_user_category_type_date", false,
				"(user_id, category_id, type, transaction_date)");
		assertIndex(indexes, "ix_transactions_user_type_date", false, "(user_id, type, transaction_date)");
		assertIndex(indexes, "ix_budgets_user_month", false, "(user_id, month)");
		assertIndex(indexes, "ix_savings_goals_user_created_id", false, "(user_id, created_at DESC, id DESC)");
		assertIndex(indexes, "ix_savings_contributions_goal_date_id", false,
				"(goal_id, contribution_date DESC, id DESC)");
	}

	@Test
	void keepsAllMoneyColumnsExactAndBusinessDatesRequired() {
		var money = jdbc.queryForList("""
				SELECT table_name || '.' || column_name FROM information_schema.columns
				WHERE table_schema = 'public' AND data_type = 'numeric' AND is_nullable = 'NO'
				  AND numeric_precision = 19 AND numeric_scale = 2
				""", String.class);
		var dates = jdbc.queryForList("""
				SELECT table_name || '.' || column_name FROM information_schema.columns
				WHERE table_schema = 'public' AND data_type = 'date' AND is_nullable = 'NO'
				""", String.class);

		assertThat(money).contains("accounts.opening_balance", "transactions.amount", "budgets.amount",
				"savings_goals.target_amount", "savings_contributions.amount");
		assertThat(dates).contains("transactions.transaction_date", "budgets.month",
				"savings_contributions.contribution_date");
	}

	@ParameterizedTest
	@ValueSource(strings = {"account", "transaction category", "budget category"})
	@Transactional
	void blocksReassigningReferencedOwnershipKeys(String resource) {
		var owner = persistOwner();
		var otherOwner = persistOwner();
		var category = new Category(owner, "Synthetic groceries", TransactionType.EXPENSE);
		entityManager.persist(category);
		String sql;
		UUID resourceId;
		String constraint;
		if (resource.equals("budget category")) {
			entityManager.persist(new Budget(owner, category, BigDecimal.TEN, MONTH));
			sql = "UPDATE categories SET user_id = ? WHERE id = ?";
			resourceId = category.getId();
			constraint = "fk_budgets_category_owner_type";
		} else {
			var account = new Account(owner, "Synthetic checking", AccountType.BANK);
			entityManager.persist(account);
			entityManager.persist(new Transaction(owner, account, category, TransactionType.EXPENSE,
					BigDecimal.ONE, null, MONTH));
			boolean accountUpdate = resource.equals("account");
			sql = accountUpdate ? "UPDATE accounts SET user_id = ? WHERE id = ?"
					: "UPDATE categories SET user_id = ? WHERE id = ?";
			resourceId = accountUpdate ? account.getId() : category.getId();
			constraint = accountUpdate ? "fk_transactions_account_owner" : "fk_transactions_category_owner_type";
		}
		entityManager.flush();

		assertThatThrownBy(() -> jdbc.update(sql, otherOwner.getId(), resourceId)).rootCause()
				.isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23503");
					assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
				});
	}

	private static void assertIndex(Map<String, String> indexes, String name, boolean unique, String keys) {
		assertThat(indexes).containsKey(name);
		assertThat(indexes.get(name)).startsWith(unique ? "CREATE UNIQUE INDEX " : "CREATE INDEX ")
				.endsWith("USING btree " + keys);
	}

	private User persistOwner() {
		var owner = new User("Synthetic integrity owner", UUID.randomUUID() + "@example.test",
				"synthetic-encoded-fixture");
		entityManager.persist(owner);
		return owner;
	}
}
