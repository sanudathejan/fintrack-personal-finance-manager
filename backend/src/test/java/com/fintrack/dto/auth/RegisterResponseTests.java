package com.fintrack.dto.auth;

import com.fintrack.entity.User;
import com.fintrack.enums.Theme;
import com.fintrack.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RegisterResponseTests {

	@Autowired
	private UserRepository users;
	@Autowired
	private JsonMapper json;
	@Autowired
	private RequestMappingHandlerMapping requestMappingHandlerMapping;

	@Test
	@Transactional
	void mapsOnlyApprovedFieldsAfterPersistence() {
		var user = users.saveAndFlush(new User("  Riley Jordan  ", " RILEY@EXAMPLE.TEST ",
				"synthetic-encoded-fixture"));
		var response = RegisterResponse.fromPersistedUser(user);

		assertThat(response.id()).isNotNull().isEqualTo(user.getId());
		assertThat(response.fullName()).isEqualTo("Riley Jordan");
		assertThat(response.email()).isEqualTo("riley@example.test");
		assertThat(response.currency()).isEqualTo("LKR");
		assertThat(response.theme()).isSameAs(Theme.SYSTEM);
		assertThat(response.createdAt()).isNotNull().isEqualTo(user.getCreatedAt());

		var expected = json.createObjectNode().put("id", user.getId().toString())
				.put("fullName", "Riley Jordan").put("email", "riley@example.test").put("currency", "LKR")
				.put("theme", "SYSTEM").put("createdAt", user.getCreatedAt().toString());
		assertThat(expected.equals(json.readTree(json.writeValueAsString(response)))).isTrue();
	}

	@Test
	void registrationRouteRemainsUnmapped() {
		assertThat(requestMappingHandlerMapping.getHandlerMethods().keySet()).noneMatch(
				mapping -> mapping.getPatternValues().contains("/api/v1/auth/register"));
	}
}
