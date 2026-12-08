package com.fintrack;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springdoc.webmvc.api.OpenApiWebMvcResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(FinTrackApplicationTests.ProtectedEndpoint.class)
class FinTrackApplicationTests {

	@LocalServerPort
	private int port;

	@Autowired
	private DataSource dataSource;

	@Autowired
	private ApplicationContext context;

	private RestClient client;

	@BeforeEach
	void configureClient() {
		client = RestClient.create("http://127.0.0.1:" + port);
	}

	@Test
	void contextUsesAnInMemoryH2DatabaseWithoutFlywayOrDefaultUsers() throws Exception {
		try (var connection = dataSource.getConnection();
				var statement = connection.createStatement();
				var result = statement.executeQuery("SELECT 1")) {
			assertThat(connection.getMetaData().getURL()).startsWith("jdbc:h2:mem:");
			assertThat(result.next()).isTrue();
			assertThat(result.getInt(1)).isEqualTo(1);
		}
		assertThat(context.getBeansOfType(Flyway.class)).isEmpty();
		assertThat(context.getBeansOfType(UserDetailsService.class)).isEmpty();
	}

	@Test
	void healthEndpointReportsUp() throws Exception {
		var response = client.get().uri("/actuator/health").retrieve().toEntity(String.class);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		JSONAssert.assertEquals("{\"status\":\"UP\"}", response.getBody(), JSONCompareMode.LENIENT);
	}

	@Test
	void documentationAndSensitiveActuatorEndpointsAreUnavailableAnonymously() {
		assertThat(context.getBeansOfType(OpenApiWebMvcResource.class)).isEmpty();
		for (String path : new String[] {"/v3/api-docs", "/swagger-ui/index.html", "/actuator/env"}) {
			assertThat(getStatus(path)).as(path).isEqualTo(401);
		}
	}

	@Test
	void protectedEndpointRequiresAuthenticationAndUnsafeRequestsRequireCsrf() {
		assertThat(getStatus("/_test/protected")).isEqualTo(401);
		assertThat(getStatus("/error")).isEqualTo(401);
		int status = client.post().uri("/_test/protected")
				.exchange((request, response) -> response.getStatusCode().value());
		assertThat(status).isEqualTo(403);
	}

	private int getStatus(String path) {
		return client.get().uri(path).exchange((request, response) -> response.getStatusCode().value());
	}

	@RestController
	static class ProtectedEndpoint {

		@GetMapping("/_test/protected")
		String protectedEndpoint() {
			return "protected";
		}
	}
}
