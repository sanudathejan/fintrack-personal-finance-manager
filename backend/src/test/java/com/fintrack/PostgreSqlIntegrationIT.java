package com.fintrack;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class PostgreSqlIntegrationIT {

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
}
