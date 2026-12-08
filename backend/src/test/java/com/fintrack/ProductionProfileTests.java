package com.fintrack;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springdoc.webmvc.api.OpenApiWebMvcResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "CORS_ALLOWED_ORIGINS=https://app.fintrack.example")
@ActiveProfiles({"test", "prod", "local"})
class ProductionProfileTests {

	@LocalServerPort
	private int port;

	@Autowired
	private ApplicationContext context;

	private RestClient client;

	@BeforeEach
	void configureClient() {
		client = RestClient.create("http://127.0.0.1:" + port);
	}

	@Test
	void productionKeepsDocumentationDisabledEvenWhenLocalIsActive() {
		assertThat(context.getBeansOfType(OpenApiWebMvcResource.class)).isEmpty();
		for (String path : new String[] {"/v3/api-docs", "/swagger-ui/index.html"}) {
			int status = client.get().uri(path).exchange((request, response) -> response.getStatusCode().value());
			assertThat(status).as(path).isEqualTo(401);
		}
	}

	@Test
	void productionOnlyAllowsApprovedOriginsMethodsAndHeaders() {
		var allowed = client.options().uri("/api/v1/transactions")
				.header(HttpHeaders.ORIGIN, "https://app.fintrack.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH")
				.retrieve().toBodilessEntity();

		assertThat(allowed.getStatusCode().value()).isEqualTo(200);
		assertThat(allowed.getHeaders().getAccessControlAllowOrigin()).isEqualTo("https://app.fintrack.example");
		assertRejectedPreflight("http://localhost:5173", "PATCH", "content-type");
		assertRejectedPreflight("https://unapproved.example", "PATCH", "content-type");
		assertRejectedPreflight("https://app.fintrack.example", "TRACE", "content-type");
		assertRejectedPreflight("https://app.fintrack.example", "PATCH", "x-unexpected");
	}

	private void assertRejectedPreflight(String origin, String method, String header) {
		client.options().uri("/api/v1/transactions")
				.header(HttpHeaders.ORIGIN, origin)
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, header)
				.exchange((request, response) -> {
					assertThat(response.getStatusCode().value()).isEqualTo(403);
					assertThat(response.getHeaders().getAccessControlAllowOrigin()).isNull();
					return null;
				});
	}
}
