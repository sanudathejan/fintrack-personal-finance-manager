package com.fintrack.dto.auth;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RegisterRequestTests {

	private static final String PASSWORD = " A Synthetic \uD83C\uDF3F Phrase ";

	@Autowired
	private Validator validator;
	@Autowired
	private JsonMapper json;

	@ParameterizedTest
	@ValueSource(strings = {"Riley Jordan", "Anne-Marie O’Connor", "李 明華"})
	void acceptsOrdinaryAndUnicodeNames(String name) {
		var request = new RegisterRequest("\t " + name + " \n", "riley@example.test", PASSWORD);

		assertThat(request.fullName()).isEqualTo(name);
		assertThat(invalidFields(request)).isEmpty();
	}

	@Test
	@ResourceLock(Resources.LOCALE)
	void canonicalizesEmailBeforeValidationUsingTheRootLocale() {
		Locale previous = Locale.getDefault();
		RegisterRequest request;
		try {
			Locale.setDefault(Locale.forLanguageTag("tr-TR"));
			request = new RegisterRequest("Riley Jordan", " \t RILEY@EXAMPLE.TEST \n", PASSWORD);
		} finally {
			Locale.setDefault(previous);
		}
		assertThat(request.email()).isEqualTo("riley@example.test");
		assertThat(invalidFields(request)).isEmpty();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidIdentityFields")
	void rejectsInvalidIdentityFields(String caseName, String field, String name, String email) {
		assertThat(invalidFields(new RegisterRequest(name, email, PASSWORD))).containsExactly(field);
	}

	private static Stream<Arguments> invalidIdentityFields() {
		String name = "Riley Jordan";
		String email = "riley@example.test";
		return Stream.of(
				Arguments.of("missing name", "fullName", null, email),
				Arguments.of("empty name", "fullName", "", email),
				Arguments.of("blank name", "fullName", " \t\u2003 ", email),
				Arguments.of("long name", "fullName", "N".repeat(101), email),
				Arguments.of("missing email", "email", name, null),
				Arguments.of("empty email", "email", name, ""),
				Arguments.of("invalid email", "email", name, "riley.example.test"),
				Arguments.of("long email", "email", name, "riley@" + ("a".repeat(50) + ".").repeat(5) + "test"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("passwordBoundaries")
	void enforcesPasswordBoundariesWithoutLeakingValues(String caseName, String password, boolean valid) {
		var request = new RegisterRequest("Riley Jordan", "riley@example.test", password);
		var violations = validator.validate(request);

		assertThat(violations.isEmpty()).isEqualTo(valid);
		if (!valid) {
			assertThat(invalidFields(request)).containsExactly("password");
			assertThat(violations.stream().allMatch(violation ->
					violation.getMessage().equals(password == null ? "Password is required"
							: "Password must contain at least 15 characters and fit within 72 UTF-8 bytes"))).isTrue();
		}
		assertThat(java.util.Objects.equals(request.password(), password)).isTrue();
	}

	private static Stream<Arguments> passwordBoundaries() {
		return Stream.of(
				Arguments.of("missing", null, false),
				Arguments.of("empty", "", false),
				Arguments.of("below code-point minimum", "x".repeat(14), false),
				Arguments.of("exact code-point minimum", "x".repeat(15), true),
				Arguments.of("64 ASCII characters", "x".repeat(64), true),
				Arguments.of("exact ASCII byte maximum", "x".repeat(72), true),
				Arguments.of("above ASCII byte maximum", "x".repeat(73), false),
				Arguments.of("supplementary code points count once", "\uD83C\uDF3F".repeat(14), false),
				Arguments.of("exact Unicode byte maximum", "\uD83C\uDF3F".repeat(18), true),
				Arguments.of("above Unicode byte maximum", "\uD83C\uDF3F".repeat(18) + "x", false),
				Arguments.of("unpaired surrogate", "x".repeat(15) + "\uD800", false),
				Arguments.of("mixed case with significant spaces", PASSWORD, true));
	}

	@Test
	void bindsOnlyRegistrationFieldsAndKeepsPasswordOutOfOutput() {
		var input = json.createObjectNode().put("fullName", "  Riley Jordan  ")
				.put("email", " RILEY@EXAMPLE.TEST ").put("password", PASSWORD);
		for (String field : Set.of("id", "userId", "passwordHash", "createdAt", "roles", "permissions",
				"isAdmin", "accessToken", "refreshToken", "accountBalance", "currency", "theme")) {
			input.put(field, "synthetic-unexpected-value");
		}
		RegisterRequest request = json.treeToValue(input, RegisterRequest.class);

		assertThat(request.fullName()).isEqualTo("Riley Jordan");
		assertThat(request.email()).isEqualTo("riley@example.test");
		assertThat(PASSWORD.equals(request.password())).isTrue();
		assertThat(invalidFields(request)).isEmpty();
		assertThat(request.toString()).isEqualTo("RegisterRequest[redacted]");
		var output = json.readTree(json.writeValueAsString(request));
		assertThat(output.equals(json.createObjectNode().put("fullName", "Riley Jordan")
				.put("email", "riley@example.test"))).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = {"{}", "{\"fullName\":null,\"email\":null,\"password\":null}"})
	void reportsOmittedAndNullFieldsDuringValidation(String input) {
		RegisterRequest request = json.readValue(input, RegisterRequest.class);

		assertThat(invalidFields(request)).containsExactlyInAnyOrder("fullName", "email", "password");
	}

	@ParameterizedTest
	@ValueSource(strings = {"{\"fullName\":123}", "{\"email\":true}", "{\"password\":123456789012345}",
			"{\"password\":{\"value\":\"synthetic-input\"}}"})
	void rejectsNonStringJsonValues(String input) {
		var error = assertThrows(JacksonException.class, () -> json.readValue(input, RegisterRequest.class));

		assertThat(error.getMessage().contains("Registration fields must be JSON strings")).isTrue();
		assertThat(error.getMessage().contains("123456789012345")).isFalse();
		assertThat(error.getMessage().contains("synthetic-input")).isFalse();
	}

	private Set<String> invalidFields(RegisterRequest request) {
		return validator.validate(request).stream().map(violation -> violation.getPropertyPath().toString())
				.collect(Collectors.toSet());
	}
}
