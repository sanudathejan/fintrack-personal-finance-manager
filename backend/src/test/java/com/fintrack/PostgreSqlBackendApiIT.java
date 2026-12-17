package com.fintrack;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class PostgreSqlBackendApiIT {
	private static final String PERIOD = "?from=2024-02-01&to=2024-03-01";
	private final HttpClient http = HttpClient.newHttpClient();
	@LocalServerPort private int port;
	@Autowired private JsonMapper json;
	@Autowired private JdbcTemplate jdbc;

	@Test
	void protectsTheHttpWorkflowAndReconcilesReportsWithOwnerScopedTotals() throws Exception {
		String firstEmail = UUID.randomUUID() + "@example.test";
		String secondEmail = UUID.randomUUID() + "@example.test";
		try {
			String owner = registerAndLogin(firstEmail);
			String other = registerAndLogin(secondEmail);
			expect("GET", "/accounts", null, null, 401);
			expect("GET", "/reports/pdf" + PERIOD, null, null, 401);
			var account = read(expect("POST", "/accounts", owner, """
					{"name":"Wallet","type":"CASH","openingBalance":"100.00"}
					""", 201));
			var category = read(expect("POST", "/categories", owner, """
					{"name":"Synthetic café","type":"EXPENSE","color":"#8080aa","icon":"coffee"}
					""", 201));
			String accountId = account.get("id").asString();
			String categoryId = category.get("id").asString();
			String transaction = """
					{"accountId":"%s","categoryId":"%s","type":"EXPENSE","amount":"12.25",
					"transactionDate":"2024-02-29","description":"=CHECK, test"}
					""".formatted(accountId, categoryId);
			var expense = read(expect("POST", "/transactions", owner, transaction, 201));
			expect("POST", "/transactions", other, transaction, 404);
			expect("PUT", "/transactions/" + expense.get("id").asString(), other, transaction, 404);
			expect("DELETE", "/categories/" + categoryId, owner, null, 409);
			expect("GET", "/accounts/" + accountId, other, null, 404);
			assertThat(read(expect("GET", "/accounts/" + accountId, owner, null, 200)).get("balance").asString())
					.isEqualTo("87.75");
			assertThat(read(expect("GET", "/transactions" + PERIOD + "&q=check&size=1", owner, null, 200))
					.get("totalItems").asInt()).isEqualTo(1);
			expect("GET", "/transactions?sort=createdAt", owner, null, 400);
			expect("POST", "/accounts", owner, "{\"name\":\"Invalid\",\"type\":0}", 400);

			var budget = read(expect("POST", "/budgets", owner,
					"{\"categoryId\":\"" + categoryId + "\",\"month\":\"2024-02\",\"amount\":\"10.00\"}", 201));
			assertThat(budget.get("status").asString()).isEqualTo("OVER_BUDGET");
			assertThat(read(expect("GET", "/budgets?month=2024-02", owner, null, 200)).size()).isEqualTo(1);
			expect("GET", "/budgets/" + budget.get("id").asString(), other, null, 404);
			var goal = read(expect("POST", "/goals", owner, "{\"name\":\"Reserve\",\"targetAmount\":\"20.00\"}", 201));
			String goalId = goal.get("id").asString();
			String contribution = "{\"amount\":\"25.00\",\"contributionDate\":\"2024-02-29\"}";
			expect("POST", "/goals/" + goalId + "/contributions", owner, contribution, 201);
			expect("POST", "/goals/" + goalId + "/contributions", other, contribution, 404);
			assertThat(read(expect("GET", "/goals/" + goalId, owner, null, 200)).get("status").asString())
					.isEqualTo("COMPLETED");
			var dashboard = read(expect("GET", "/dashboard?month=2024-02", owner, null, 200));
			assertThat(dashboard.get("period").get("expenses").asString()).isEqualTo("12.25");
			assertThat(dashboard.get("totalAccountBalance").asString()).isEqualTo("87.75");
			assertThat(read(expect("GET", "/analytics/monthly" + PERIOD, owner, null, 200))
					.get("months").get(0).get("netCashFlow").asString()).isEqualTo("-12.25");
			assertThat(read(expect("GET", "/analytics/categories" + PERIOD, other, null, 200))
					.get("categories").isEmpty()).isTrue();

			var csv = expect("GET", "/reports/csv" + PERIOD, owner, null, 200);
			assertThat(csv.headers().firstValue("Content-Disposition")).hasValueSatisfying(value ->
					assertThat(value).contains("attachment", ".csv"));
			assertThat(new String(csv.body(), StandardCharsets.UTF_8)).contains("12.25", "'=CHECK, test");
			assertThat(new String(expect("GET", "/reports/csv" + PERIOD, other, null, 200).body(), StandardCharsets.UTF_8))
					.doesNotContain("12.25", "CHECK");
			try (var pdf = Loader.loadPDF(expect("GET", "/reports/pdf" + PERIOD, owner, null, 200).body())) {
				assertThat(new PDFTextStripper().getText(pdf)).contains("Financial Summary", "12.25");
			}
			expect("DELETE", "/goals/" + goalId, owner, null, 409);
		} finally {
			clean(firstEmail);
			clean(secondEmail);
		}
	}

	private String registerAndLogin(String email) throws Exception {
		String credentials = json.createObjectNode().put("email", email).put("fullName", "Synthetic API user")
				.put("password", " synthetic account password ").toString();
		expect("POST", "/auth/register", null, credentials, 201);
		return read(expect("POST", "/auth/login", null, credentials, 200)).get("accessToken").asString();
	}

	private HttpResponse<byte[]> expect(String method, String path, String token, String body, int status)
			throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1" + path))
				.timeout(Duration.ofSeconds(10));
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		if (body != null) {
			request.header("Content-Type", "application/json");
		}
		var response = http.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
				: HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofByteArray());
		assertThat(response.statusCode()).as(method + " " + path).isEqualTo(status);
		return response;
	}

	private JsonNode read(HttpResponse<byte[]> response) {
		return json.readTree(response.body());
	}

	private void clean(String email) {
		String owner = "(SELECT id FROM users WHERE email = ?)";
		jdbc.update("DELETE FROM savings_contributions WHERE goal_id IN (SELECT id FROM savings_goals WHERE user_id = "
				+ owner + ")", email);
		for (String table : new String[] {"transactions", "budgets", "savings_goals", "categories", "accounts"}) {
			jdbc.update("DELETE FROM " + table + " WHERE user_id = " + owner, email);
		}
		jdbc.update("DELETE FROM users WHERE email = ?", email);
	}
}
