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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class SavingsContributionTests {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";
	private static final User OWNER = new User("Synthetic Owner", "owner@example.test", ENCODED_FIXTURE);
	private static final SavingsGoal GOAL = new SavingsGoal(OWNER, "Emergency fund", new BigDecimal("25.50"),
			LocalDate.of(1999, 12, 31));
	private static final LocalDate LEAP_DAY = LocalDate.of(2000, 2, 29);
	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@ParameterizedTest
	@CsvSource({"0.01, 1999-06-10", "1500.75, 2000-02-29", "99999999999999999.99, 2099-12-31"})
	void acceptsExactPositiveAmountsAndPreservesExplicitDates(String amount, String date) {
		var expectedAmount = new BigDecimal(amount);
		var expectedDate = LocalDate.parse(date);
		var contribution = new SavingsContribution(GOAL, expectedAmount, expectedDate);

		assertThat(contribution.getGoal()).isSameAs(GOAL);
		assertThat(contribution.getAmount()).isEqualTo(expectedAmount);
		assertThat(contribution.getContributionDate()).isEqualTo(expectedDate);
		assertThat(VALIDATORS.getValidator().validate(contribution)).isEmpty();
	}

	@ParameterizedTest(name = "rejects invalid {0}")
	@MethodSource("invalidContributions")
	void rejectsInvalidFields(String field, SavingsContribution contribution) {
		assertThat(VALIDATORS.getValidator().validate(contribution))
				.extracting(violation -> violation.getPropertyPath().toString()).containsOnly(field);
	}

	private static Stream<Arguments> invalidContributions() {
		return Stream.of(
				Arguments.of("goal", new SavingsContribution(null, BigDecimal.ONE, LEAP_DAY)),
				Arguments.of("contributionDate", new SavingsContribution(GOAL, BigDecimal.ONE, null)),
				Arguments.of("amount", new SavingsContribution(GOAL, null, LEAP_DAY)),
				Arguments.of("amount", new SavingsContribution(GOAL, BigDecimal.ZERO, LEAP_DAY)),
				Arguments.of("amount", new SavingsContribution(GOAL, new BigDecimal("-0.01"), LEAP_DAY)),
				Arguments.of("amount", new SavingsContribution(GOAL, new BigDecimal("1.001"), LEAP_DAY)),
				Arguments.of("amount", new SavingsContribution(GOAL, new BigDecimal("100000000000000000.00"), LEAP_DAY)));
	}

	@Test
	void excludesGoalAndOwnerFromJsonAndToString() {
		var contribution = new SavingsContribution(GOAL, new BigDecimal("1500.75"), LEAP_DAY);
		String json = JsonMapper.builder().build().writeValueAsString(contribution);

		assertThat(json).contains("1500.75")
				.doesNotContain("\"goal\"", "\"user\"", GOAL.getName(), OWNER.getEmail(), ENCODED_FIXTURE);
		assertThat(contribution.toString()).doesNotContain(GOAL.toString(), GOAL.getName(), OWNER.toString(),
				OWNER.getEmail(), ENCODED_FIXTURE);
	}
}
