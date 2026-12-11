package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Stream;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class SavingsGoalTests {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";
	private static final User OWNER = new User("Synthetic Owner", "owner@example.test", ENCODED_FIXTURE);
	private static final BigDecimal TARGET = new BigDecimal("125.50");
	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@ParameterizedTest
	@ValueSource(strings = {"0.01", "125.50", "99999999999999999.99"})
	void acceptsExactPositiveTargets(String value) {
		var amount = new BigDecimal(value);
		var goal = new SavingsGoal(OWNER, "Emergency fund", amount, null);

		assertThat(goal.getUser()).isSameAs(OWNER);
		assertThat(goal.getTargetAmount()).isEqualTo(amount);
		assertThat(VALIDATORS.getValidator().validate(goal)).isEmpty();
	}

	@Test
	void stripsNameBeforeValidationAndAcceptsTheLengthLimit() {
		String name = "a".repeat(120);
		var goal = new SavingsGoal(OWNER, " \t " + name + " \n", TARGET, null);

		assertThat(goal.getName()).isEqualTo(name);
		assertThat(VALIDATORS.getValidator().validate(goal)).isEmpty();
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = {"2000-02-29", "2001-12-31", "2099-06-30"})
	void preservesOptionalHistoricalLeapDayAndFutureDeadlines(String date) {
		LocalDate deadline = date == null ? null : LocalDate.parse(date);
		var goal = new SavingsGoal(OWNER, "Emergency fund", TARGET, deadline);

		assertThat(goal.getDeadline()).isEqualTo(deadline);
		assertThat(VALIDATORS.getValidator().validate(goal)).isEmpty();
	}

	@ParameterizedTest(name = "rejects invalid {0}")
	@MethodSource("invalidGoals")
	void rejectsInvalidFields(String field, SavingsGoal goal) {
		assertThat(VALIDATORS.getValidator().validate(goal))
				.extracting(violation -> violation.getPropertyPath().toString()).containsOnly(field);
	}

	private static Stream<Arguments> invalidGoals() {
		return Stream.of(
				Arguments.of("user", new SavingsGoal(null, "Emergency fund", TARGET, null)),
				Arguments.of("name", new SavingsGoal(OWNER, null, TARGET, null)),
				Arguments.of("name", new SavingsGoal(OWNER, " \t\n", TARGET, null)),
				Arguments.of("name", new SavingsGoal(OWNER, "a".repeat(121), TARGET, null)),
				Arguments.of("targetAmount", new SavingsGoal(OWNER, "Emergency fund", null, null)),
				Arguments.of("targetAmount", new SavingsGoal(OWNER, "Emergency fund", BigDecimal.ZERO, null)),
				Arguments.of("targetAmount", new SavingsGoal(OWNER, "Emergency fund", new BigDecimal("-0.01"), null)),
				Arguments.of("targetAmount", new SavingsGoal(OWNER, "Emergency fund", new BigDecimal("1.001"), null)),
				Arguments.of("targetAmount", new SavingsGoal(OWNER, "Emergency fund",
						new BigDecimal("100000000000000000.00"), null)));
	}

	@Test
	void excludesOwnerFromJsonAndToString() {
		var goal = new SavingsGoal(OWNER, "Emergency fund", TARGET, null);
		String json = JsonMapper.builder().build().writeValueAsString(goal);

		assertThat(json).contains("Emergency fund", "125.50")
				.doesNotContain("\"user\"", OWNER.getEmail(), ENCODED_FIXTURE);
		assertThat(goal.toString()).doesNotContain(OWNER.toString(), OWNER.getEmail(), ENCODED_FIXTURE);
	}
}
