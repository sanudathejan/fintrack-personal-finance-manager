package com.fintrack;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class PostgreSqlAuthenticationIntegrationIT {
	@Autowired
	private AuthService service;
	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void concurrentRegistrationCreatesExactlyOneCanonicalUser() throws Exception {
		String email = UUID.randomUUID() + "@example.test";
		var request = new RegisterRequest("Synthetic account", email, " synthetic registration phrase ");
		var ready = new CountDownLatch(2);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var first = executor.submit(() -> registerConcurrently(request, ready));
			var second = executor.submit(() -> registerConcurrently(request, ready));
			assertThat(first.get(20, TimeUnit.SECONDS)).isIn(201, 409);
			assertThat(second.get(20, TimeUnit.SECONDS)).isEqualTo(first.get() == 201 ? 409 : 201);
			assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email))
					.isEqualTo(1);
		} finally {
			jdbc.update("DELETE FROM categories WHERE user_id = (SELECT id FROM users WHERE email = ?)", email);
			jdbc.update("DELETE FROM users WHERE email = ?", email);
		}
	}

	private int registerConcurrently(RegisterRequest request, CountDownLatch ready) throws InterruptedException {
		ready.countDown();
		if (!ready.await(5, TimeUnit.SECONDS)) {
			throw new IllegalStateException("Registration workers did not start together");
		}
		try {
			service.register(request);
			return 201;
		} catch (ApiFailure conflict) {
			return conflict.status().value();
		}
	}
}
