package com.fintrack;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.fintrack.entity.Account;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountType;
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
class PostgreSqlAccountIntegrationIT {

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Flyway flyway;

	@Test
	void flywayAppliedV1AndV2AndCreatedAccounts() {
		assertThat(flyway.info().applied())
				.extracting(migration -> migration.getScript())
				.contains("V1__create_users_table.sql", "V2__create_accounts_table.sql");
		assertThat(jdbc.queryForObject("SELECT to_regclass('public.accounts') IS NOT NULL", Boolean.class)).isTrue();
	}

	@Test
	@Transactional
	void persistsSeparateOwnersAndExactBalancesWithGeneratedIdsAndTimestamps() {
		Instant before = Instant.now().minusSeconds(5);
		var firstOwner = createUser();
		var secondOwner = createUser();
		var cash = new Account(firstOwner, " Daily ", AccountType.CASH, new BigDecimal("99999999999999999.99"));
		var bank = new Account(firstOwner, "Checking", AccountType.BANK, new BigDecimal("-72.35"));
		var savings = new Account(secondOwner, "daily", AccountType.SAVINGS);
		entityManager.persist(cash);
		entityManager.persist(bank);
		entityManager.persist(savings);
		entityManager.flush();
		assertThat(new UUID[] {cash.getId(), bank.getId(), savings.getId()}).doesNotContainNull().doesNotHaveDuplicates();
		assertThat(cash.getCreatedAt()).isBetween(before, Instant.now().plusSeconds(5));
		entityManager.clear();

		var savedCash = entityManager.find(Account.class, cash.getId());
		assertThat(entityManager.getEntityManagerFactory().getPersistenceUnitUtil().isLoaded(savedCash, "user")).isFalse();
		assertThat(savedCash.getUser().getId()).isEqualTo(firstOwner.getId());
		assertThat(savedCash.getName()).isEqualTo("Daily");
		assertThat(savedCash.getType()).isEqualTo(AccountType.CASH);
		assertThat(savedCash.getOpeningBalance()).isEqualTo(cash.getOpeningBalance());
		assertThat(savedCash.getCreatedAt()).isEqualTo(cash.getCreatedAt());
		var savedBank = entityManager.find(Account.class, bank.getId());
		assertThat(savedBank.getUser().getId()).isEqualTo(firstOwner.getId());
		assertThat(savedBank.getOpeningBalance()).isEqualTo(bank.getOpeningBalance());
		var savedSavings = entityManager.find(Account.class, savings.getId());
		assertThat(savedSavings.getUser().getId()).isEqualTo(secondOwner.getId());
		assertThat(savedSavings.getOpeningBalance()).isEqualTo(new BigDecimal("0.00"));
	}

	@Test
	@Transactional
	void databaseSuppliesOpeningBalanceAndCreationTimeDefaults() {
		var owner = createUser();
		var id = UUID.randomUUID();
		jdbc.update("INSERT INTO accounts (id, user_id, name, type) VALUES (?, ?, ?, ?)",
				id, owner.getId(), "Default opening", "CASH");

		var stored = entityManager.find(Account.class, id);
		assertThat(stored.getOpeningBalance()).isEqualTo(new BigDecimal("0.00"));
		assertThat(stored.getCreatedAt()).isNotNull();
	}

	@Test
	@Transactional
	void databaseRejectsMissingOwner() {
		assertThatThrownBy(() -> insertAccount(null, "Daily", "CASH", "0"))
				.rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23502");
					assertThat(error.getServerErrorMessage().getColumn()).isEqualTo("user_id");
				});
	}

	@Test
	@Transactional
	void databaseRejectsNonexistentOwner() {
		assertPostgresConstraint(() -> insertAccount(UUID.randomUUID(), "Daily", "CASH", "0"),
				"23503", "fk_accounts_user");
	}

	@Test
	@Transactional
	void databaseRestrictsDeletionOfAnOwnerWithAccounts() {
		var owner = createUser();
		insertAccount(owner.getId(), "Daily", "CASH", "0");

		assertPostgresConstraint(() -> jdbc.update("DELETE FROM users WHERE id = ?", owner.getId()),
				"23503", "fk_accounts_user");
	}

	@Test
	@Transactional
	void databaseRejectsCaseInsensitiveDuplicateNamesForOneOwner() {
		var owner = createUser();
		insertAccount(owner.getId(), "Daily", "CASH", "0");

		assertPostgresConstraint(() -> insertAccount(owner.getId(), "DAILY", "BANK", "0"),
				"23505", "uq_accounts_user_name_normalized");
	}

	@ParameterizedTest(name = "enforces {0}")
	@CsvSource(value = {
			"ck_accounts_name_normalized | ' ' | CASH | 0",
			"ck_accounts_name_normalized | ' Daily' | CASH | 0",
			"ck_accounts_type_allowed | Daily | OTHER | 0",
			"ck_accounts_opening_balance_not_nan | Daily | CASH | NaN"
	}, delimiter = '|')
	@Transactional
	void databaseEnforcesAccountChecks(String constraint, String name, String type, String balance) {
		var owner = createUser();

		assertPostgresConstraint(() -> insertAccount(owner.getId(), name, type, balance), "23514", constraint);
	}

	@ParameterizedTest
	@ValueSource(strings = {"1.001", "100000000000000000.00"})
	@Transactional
	void jpaRejectsExcessScaleAndPrecisionBeforeWriting(String amount) {
		var account = new Account(createUser(), "Daily", AccountType.BANK, new BigDecimal(amount));

		assertThatThrownBy(() -> {
			entityManager.persist(account);
			entityManager.flush();
		}).isInstanceOfSatisfying(ConstraintViolationException.class, error ->
				assertThat(error.getConstraintViolations())
						.extracting(violation -> violation.getPropertyPath().toString())
						.containsOnly("openingBalance"));
	}

	private User createUser() {
		var user = new User("Synthetic Account Owner", UUID.randomUUID() + "@example.test",
				"synthetic-encoded-password-fixture");
		entityManager.persist(user);
		entityManager.flush();
		return user;
	}

	private void insertAccount(UUID owner, String name, String type, String balance) {
		jdbc.update("""
				INSERT INTO accounts (id, user_id, name, type, opening_balance)
				VALUES (?, ?, ?, ?, CAST(? AS NUMERIC))
				""", UUID.randomUUID(), owner, name, type, balance);
	}

	private static void assertPostgresConstraint(ThrowingCallable write, String state, String constraint) {
		assertThatThrownBy(write).rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
			assertThat(error.getSQLState()).isEqualTo(state);
			assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
		});
	}
}
