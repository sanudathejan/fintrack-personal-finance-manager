package com.fintrack;

import java.util.UUID;

import com.fintrack.entity.Category;
import com.fintrack.entity.User;
import com.fintrack.enums.TransactionType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
class PostgreSqlCategoryIntegrationIT {

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Flyway flyway;

	@Test
	void flywayCreatedCategoriesAndBothOwnershipKeys() {
		assertThat(flyway.info().applied()).extracting(migration -> migration.getScript())
				.contains("V1__create_users_table.sql", "V2__create_accounts_table.sql", "V3__create_categories_table.sql");
		assertThat(jdbc.queryForList("""
				SELECT pg_get_constraintdef(oid)
				FROM pg_constraint
				WHERE conrelid = 'public.categories'::regclass AND contype = 'u'
				""", String.class)).contains("UNIQUE (user_id, id)", "UNIQUE (user_id, id, type)");
	}

	@Test
	@Transactional
	void persistsTypesAndAllowsNamesAcrossTypesAndOwners() {
		var owner = createUser();
		var otherOwner = createUser();
		var income = new Category(owner, " General ", TransactionType.INCOME, "#aB12fc", "wallet");
		var expense = new Category(owner, "general", TransactionType.EXPENSE);
		var otherIncome = new Category(otherOwner, "GENERAL", TransactionType.INCOME);
		entityManager.persist(income);
		entityManager.persist(expense);
		entityManager.persist(otherIncome);
		entityManager.flush();
		assertThat(new UUID[] {income.getId(), expense.getId(), otherIncome.getId()})
				.doesNotContainNull().doesNotHaveDuplicates();
		entityManager.clear();

		var savedIncome = entityManager.find(Category.class, income.getId());
		assertThat(entityManager.getEntityManagerFactory().getPersistenceUnitUtil().isLoaded(savedIncome, "user")).isFalse();
		assertThat(savedIncome.getUser().getId()).isEqualTo(owner.getId());
		assertThat(savedIncome.getType()).isEqualTo(TransactionType.INCOME);
		assertThat(savedIncome.getName()).isEqualTo("General");
		assertThat(savedIncome.getColor()).isEqualTo("#AB12FC");
		assertThat(savedIncome.getIcon()).isEqualTo("wallet");
		var savedExpense = entityManager.find(Category.class, expense.getId());
		assertThat(savedExpense.getUser().getId()).isEqualTo(owner.getId());
		assertThat(savedExpense.getType()).isEqualTo(TransactionType.EXPENSE);
		assertThat(savedExpense.getColor()).isNull();
		assertThat(savedExpense.getIcon()).isNull();
		assertThat(entityManager.find(Category.class, otherIncome.getId()).getUser().getId()).isEqualTo(otherOwner.getId());
	}

	@Test
	@Transactional
	void rejectsDuplicateNameAfterCaseAndWhitespaceNormalization() {
		var owner = createUser();
		entityManager.persist(new Category(owner, "General", TransactionType.EXPENSE));
		entityManager.flush();

		assertPostgresConstraint(() -> {
			entityManager.persist(new Category(owner, " \tGENERAL\n", TransactionType.EXPENSE));
			entityManager.flush();
		}, "23505", "uq_categories_user_type_name_normalized");
	}

	@Test
	@Transactional
	void databaseRejectsMissingOwner() {
		assertThatThrownBy(() -> insertCategory(null, "General", "INCOME", null, null))
				.rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23502");
					assertThat(error.getServerErrorMessage().getColumn()).isEqualTo("user_id");
				});
	}

	@Test
	@Transactional
	void databaseRejectsNonexistentOwner() {
		assertPostgresConstraint(() -> insertCategory(UUID.randomUUID(), "General", "INCOME", null, null),
				"23503", "fk_categories_user");
	}

	@Test
	@Transactional
	void databaseRestrictsDeletionOfOwnerWithCategories() {
		var owner = createUser();
		insertCategory(owner.getId(), "General", "INCOME", null, null);

		assertPostgresConstraint(() -> jdbc.update("DELETE FROM users WHERE id = ?", owner.getId()),
				"23503", "fk_categories_user");
	}

	@ParameterizedTest(name = "enforces {0}")
	@CsvSource(value = {
			"ck_categories_name_normalized | ' ' | INCOME | NULL | NULL",
			"ck_categories_name_normalized | ' General' | INCOME | NULL | NULL",
			"ck_categories_type_allowed | General | OTHER | NULL | NULL",
			"ck_categories_color_format | General | INCOME | #FF00GG | NULL",
			"ck_categories_color_format | General | INCOME | #ff00ff | NULL",
			"ck_categories_icon_format | General | INCOME | NULL | '<svg>'",
			"ck_categories_icon_format | General | INCOME | NULL | ''"
	}, delimiter = '|', nullValues = "NULL")
	@Transactional
	void databaseEnforcesCategoryChecks(String constraint, String name, String type, String color, String icon) {
		var owner = createUser();

		assertPostgresConstraint(() -> insertCategory(owner.getId(), name, type, color, icon), "23514", constraint);
	}

	private User createUser() {
		var user = new User("Synthetic Category Owner", UUID.randomUUID() + "@example.test",
				"synthetic-encoded-password-fixture");
		entityManager.persist(user);
		entityManager.flush();
		return user;
	}

	private void insertCategory(UUID owner, String name, String type, String color, String icon) {
		jdbc.update("INSERT INTO categories (id, user_id, name, type, color, icon) VALUES (?, ?, ?, ?, ?, ?)",
				UUID.randomUUID(), owner, name, type, color, icon);
	}

	private static void assertPostgresConstraint(ThrowingCallable write, String state, String constraint) {
		assertThatThrownBy(write).rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
			assertThat(error.getSQLState()).isEqualTo(state);
			assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
		});
	}
}
