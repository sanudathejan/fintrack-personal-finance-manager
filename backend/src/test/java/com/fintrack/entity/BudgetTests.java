package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Stream;

import com.fintrack.enums.TransactionType;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class BudgetTests {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";
	private static final User OWNER = new User("Synthetic Owner", "owner@example.test", ENCODED_FIXTURE);
	private static final Category CATEGORY = new Category(OWNER, "Groceries", TransactionType.EXPENSE);
	private static final LocalDate MONTH = LocalDate.of(2026, 1, 1);
	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@ParameterizedTest
	@ValueSource(strings = {"0.01", "12.34", "99999999999999999.99"})
	void acceptsExactPositiveAmounts(String value) {
		var amount = new BigDecimal(value);
		var budget = new Budget(OWNER, CATEGORY, amount, MONTH);

		assertThat(budget.getUser()).isSameAs(OWNER);
		assertThat(budget.getCategory()).isSameAs(CATEGORY);
		assertThat(budget.getAmount()).isEqualTo(amount);
		assertThat(budget.getMonth()).isEqualTo(MONTH);
		assertThat(VALIDATORS.getValidator().validate(budget)).isEmpty();
	}

	@ParameterizedTest
	@CsvSource({
			"2026-01-01, 2026-01-01",
			"2026-01-31, 2026-01-01",
			"2025-12-31, 2025-12-01",
			"2024-02-29, 2024-02-01",
			"2025-02-28, 2025-02-01"
	})
	void normalizesMonthToTheFirstDay(String date, String month) {
		var budget = new Budget(OWNER, CATEGORY, BigDecimal.ONE, LocalDate.parse(date));

		assertThat(budget.getMonth()).isEqualTo(LocalDate.parse(month));
		assertThat(VALIDATORS.getValidator().validate(budget)).isEmpty();
	}

	@ParameterizedTest(name = "rejects invalid {0}")
	@MethodSource("invalidBudgets")
	void rejectsInvalidFields(String field, Budget budget) {
		assertThat(VALIDATORS.getValidator().validate(budget))
				.extracting(violation -> violation.getPropertyPath().toString()).containsOnly(field);
	}

	private static Stream<Arguments> invalidBudgets() {
		return Stream.of(
				Arguments.of("user", new Budget(null, CATEGORY, BigDecimal.ONE, MONTH)),
				Arguments.of("category", new Budget(OWNER, null, BigDecimal.ONE, MONTH)),
				Arguments.of("month", new Budget(OWNER, CATEGORY, BigDecimal.ONE, null)),
				Arguments.of("amount", new Budget(OWNER, CATEGORY, null, MONTH)),
				Arguments.of("amount", new Budget(OWNER, CATEGORY, BigDecimal.ZERO, MONTH)),
				Arguments.of("amount", new Budget(OWNER, CATEGORY, new BigDecimal("-0.01"), MONTH)),
				Arguments.of("amount", new Budget(OWNER, CATEGORY, new BigDecimal("100000000000000000.00"), MONTH)),
				Arguments.of("amount", new Budget(OWNER, CATEGORY, new BigDecimal("1.001"), MONTH)));
	}

	@Test
	void excludesRelationshipsFromJsonAndToString() {
		var budget = new Budget(OWNER, CATEGORY, new BigDecimal("12.34"), MONTH);
		String json = JsonMapper.builder().build().writeValueAsString(budget);

		assertThat(json).contains("12.34")
				.doesNotContain("\"user\"", "\"category\"", "categoryType", OWNER.getEmail(), ENCODED_FIXTURE);
		assertThat(budget.toString()).doesNotContain(OWNER.toString(), CATEGORY.toString(),
				OWNER.getEmail(), ENCODED_FIXTURE);
	}
}
