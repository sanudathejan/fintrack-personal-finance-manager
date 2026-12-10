package com.fintrack.entity;

import java.util.stream.Stream;

import com.fintrack.enums.Theme;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class UserTests {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";
	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@Test
	void defaultsToLkrAndSystemTheme() {
		var user = new User("Test User", "user@example.test", ENCODED_FIXTURE);

		assertThat(user.getCurrency()).isEqualTo("LKR");
		assertThat(user.getTheme()).isEqualTo(Theme.SYSTEM);
	}

	@Test
	void normalizesEmailAndValidatesValidFields() {
		var user = new User(" Test User ", "\tUSER@Example.TEST \n", ENCODED_FIXTURE, "USD", Theme.DARK);

		assertThat(user.getFullName()).isEqualTo("Test User");
		assertThat(user.getEmail()).isEqualTo("user@example.test");
		assertThat(VALIDATORS.getValidator().validate(user)).isEmpty();
	}

	@ParameterizedTest(name = "rejects {0}")
	@MethodSource("invalidUsers")
	void rejectsInvalidFields(String field, User user) {
		var violations = VALIDATORS.getValidator().validate(user);

		assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
				.containsOnly(field);
		assertThat(violations).extracting(ConstraintViolation::getMessage)
				.noneMatch(message -> message.contains(ENCODED_FIXTURE));
	}

	private static Stream<Arguments> invalidUsers() {
		return Stream.of(
				Arguments.of("fullName", new User(" \t\n", "user@example.test", ENCODED_FIXTURE)),
				Arguments.of("fullName", new User("x".repeat(101), "user@example.test", ENCODED_FIXTURE)),
				Arguments.of("email", new User("Test User", " \t\n", ENCODED_FIXTURE)),
				Arguments.of("email", new User("Test User", "not-an-email", ENCODED_FIXTURE)),
				Arguments.of("email", new User("Test User", "long-local-part@" + ("a".repeat(60) + ".").repeat(4) + "test", ENCODED_FIXTURE)),
				Arguments.of("passwordHash", new User("Test User", "user@example.test", " \t\n")),
				Arguments.of("passwordHash", new User("Test User", "user@example.test", ENCODED_FIXTURE.repeat(10))),
				Arguments.of("currency", new User("Test User", "user@example.test", ENCODED_FIXTURE, "usd", Theme.SYSTEM)),
				Arguments.of("theme", new User("Test User", "user@example.test", ENCODED_FIXTURE, "LKR", null)));
	}

	@Test
	void excludesPasswordHashFromJsonAndToString() {
		var user = new User("Test User", "user@example.test", ENCODED_FIXTURE);
		String json = JsonMapper.builder().build().writeValueAsString(user);

		assertThat(user.toString()).doesNotContain(ENCODED_FIXTURE);
		assertThat(json).contains("user@example.test").doesNotContain("passwordHash", ENCODED_FIXTURE);
	}
}
