package com.fintrack;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import javax.sql.DataSource;

import com.fintrack.entity.User;
import com.fintrack.enums.Theme;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class PostgreSqlIntegrationIT {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";

	@LocalServerPort
	private int port;

	@Autowired
	private DataSource dataSource;

	@Autowired
	private Flyway flyway;

	@Autowired
	private HealthEndpoint healthEndpoint;

	@Autowired
	private Environment environment;

	@Autowired
	private JdbcTemplate jdbc;

	@PersistenceContext
	private EntityManager entityManager;

	@Test
	void localApplicationUsesPostgreSqlAndReportsHealthy() throws Exception {
		assertThat(dataSource).isInstanceOf(HikariDataSource.class);
		try (var connection = dataSource.getConnection();
				var statement = connection.createStatement();
				var result = statement.executeQuery("SELECT current_database(), current_user, 1")) {
			var metadata = connection.getMetaData();
			assertThat(metadata.getDatabaseProductName()).isEqualTo("PostgreSQL");
			assertThat(metadata.getDatabaseMajorVersion()).isEqualTo(17);
			assertThat(result.next()).isTrue();
			assertThat(result.getString(1)).isEqualTo(connection.getCatalog());
			assertThat(result.getString(2)).isEqualTo(environment.getRequiredProperty("spring.datasource.username"));
			assertThat(result.getInt(3)).isEqualTo(1);
		}

		assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
		var databaseHealth = healthEndpoint.healthForPath("db");
		assertThat(databaseHealth).isNotNull();
		assertThat(databaseHealth.getStatus().getCode()).isEqualTo("UP");

		var client = RestClient.create("http://127.0.0.1:" + port);
		var health = client.get().uri("/actuator/health").retrieve().toEntity(String.class);
		assertThat(health.getStatusCode().value()).isEqualTo(200);
		assertThat(health.getBody()).contains("\"status\":\"UP\"").doesNotContain("\"components\"", "\"details\"");
	}

	@Test
	void flywayAppliedV1AndCreatedTheUsersTable() {
		assertThat(flyway.info().applied()).anySatisfy(migration -> {
			assertThat(migration.getVersion()).isEqualTo(MigrationVersion.fromVersion("1"));
			assertThat(migration.getScript()).isEqualTo("V1__create_users_table.sql");
		});
		assertThat(jdbc.queryForObject("SELECT to_regclass('public.users') IS NOT NULL", Boolean.class)).isTrue();
	}

	@Test
	@Transactional
	void persistsUserWithGeneratedUuidAndDatabaseTimestamp() {
		var user = new User("Synthetic User", syntheticEmail(), ENCODED_FIXTURE);
		var before = Instant.now().minusSeconds(5);

		entityManager.persist(user);
		entityManager.flush();
		assertThat(user.getId()).isNotNull();
		assertThat(user.getCreatedAt()).isBetween(before, Instant.now().plusSeconds(5));

		entityManager.clear();
		var stored = entityManager.find(User.class, user.getId());
		assertThat(stored).isNotNull();
		assertThat(stored.getId()).isEqualTo(user.getId());
		assertThat(stored.getCreatedAt()).isEqualTo(user.getCreatedAt());
		assertThat(stored.getEmail()).isEqualTo(user.getEmail());
		assertThat(stored.getCurrency()).isEqualTo("LKR");
		assertThat(stored.getTheme()).isEqualTo(Theme.SYSTEM);
	}

	@Test
	@Transactional
	void appliesDatabaseDefaultsWhenColumnsAreOmitted() {
		var id = UUID.randomUUID();
		jdbc.update("INSERT INTO users (id, full_name, email, password_hash) VALUES (?, ?, ?, ?)",
				id, "Synthetic User", syntheticEmail(), ENCODED_FIXTURE);

		var stored = entityManager.find(User.class, id);
		assertThat(stored.getCurrency()).isEqualTo("LKR");
		assertThat(stored.getTheme()).isEqualTo(Theme.SYSTEM);
		assertThat(stored.getCreatedAt()).isNotNull();
	}

	@Test
	@Transactional
	void rejectsDuplicateNormalizedEmail() {
		String email = syntheticEmail();
		entityManager.persist(new User("Synthetic User", email, ENCODED_FIXTURE));
		entityManager.flush();
		entityManager.persist(new User("Duplicate User", " " + email.toUpperCase(Locale.ROOT) + " ", ENCODED_FIXTURE));

		assertThatThrownBy(entityManager::flush).rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
			assertThat(error.getSQLState()).isEqualTo("23505");
			assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo("uq_users_email");
		});
	}

	@ParameterizedTest(name = "enforces {0}")
	@CsvSource(value = {
			"ck_users_full_name_not_blank | ' ' | generated | placeholder | LKR | SYSTEM",
			"ck_users_email_normalized | Synthetic User | User@Example.test | placeholder | LKR | SYSTEM",
			"ck_users_email_normalized | Synthetic User | '' | placeholder | LKR | SYSTEM",
			"ck_users_password_hash_not_blank | Synthetic User | generated | ' ' | LKR | SYSTEM",
			"ck_users_currency_format | Synthetic User | generated | placeholder | lkr | SYSTEM",
			"ck_users_theme_allowed | Synthetic User | generated | placeholder | LKR | AUTO"
	}, delimiter = '|')
	@Transactional
	void enforcesUserCheckConstraints(String constraint, String name, String email, String hash, String currency, String theme) {
		String candidate = email.equals("generated") ? syntheticEmail() : email;
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO users (id, full_name, email, password_hash, currency, theme)
				VALUES (?, ?, ?, ?, ?, ?)
				""", UUID.randomUUID(), name, candidate, hash, currency, theme))
				.rootCause().isInstanceOfSatisfying(PSQLException.class, error -> {
					assertThat(error.getSQLState()).isEqualTo("23514");
					assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint);
				});
	}

	private static String syntheticEmail() {
		return "fintrack-smoke-" + UUID.randomUUID() + "@example.test";
	}
}
