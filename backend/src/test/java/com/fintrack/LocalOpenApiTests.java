package com.fintrack;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"test", "local"})
class LocalOpenApiTests {

	@LocalServerPort
	private int port;

	private RestClient client;

	@BeforeEach
	void configureClient() {
		client = RestClient.create("http://127.0.0.1:" + port);
	}

	@Test
	void localProfileServesOpenApiMetadata() throws Exception {
		var response = client.get().uri("/v3/api-docs").retrieve().toEntity(String.class);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		JSONAssert.assertEquals("""
				{"info":{"title":"FinTrack REST API","version":"1.0.0",
				"description":"REST API for the FinTrack Personal Finance Management Platform.",
				"contact":{"name":"Sanuda Thejan"}}}
				""", response.getBody(), JSONCompareMode.LENIENT);
	}

	@Test
	void localProfileServesSwaggerUiAndItsOpenApiConfiguration() throws Exception {
		var ui = client.get().uri("/swagger-ui/index.html").retrieve().toEntity(String.class);
		var config = client.get().uri("/v3/api-docs/swagger-config").retrieve().toEntity(String.class);

		assertThat(ui.getStatusCode().value()).isEqualTo(200);
		assertThat(ui.getBody()).contains("Swagger UI");
		assertThat(config.getStatusCode().value()).isEqualTo(200);
		JSONAssert.assertEquals("{\"url\":\"/v3/api-docs\"}", config.getBody(), JSONCompareMode.LENIENT);
	}

	@Test
	void localProfileAllowsFrontendPreflightButProtectsTheApiRequest() {
		String origin = "http://localhost:5173";
		var preflight = client.options().uri("/api/v1/transactions")
				.header(HttpHeaders.ORIGIN, origin)
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type")
				.retrieve().toBodilessEntity();

		assertThat(preflight.getStatusCode().value()).isEqualTo(200);
		assertThat(preflight.getHeaders().getAccessControlAllowOrigin()).isEqualTo(origin);
		assertThat(preflight.getHeaders().containsHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)).isFalse();
		client.get().uri("/api/v1/transactions").header(HttpHeaders.ORIGIN, origin).exchange((request, response) -> {
			assertThat(response.getStatusCode().value()).isEqualTo(401);
			assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo(origin);
			return null;
		});
	}
}
