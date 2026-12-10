package com.fintrack.entity;

import java.util.stream.Stream;

import com.fintrack.enums.TransactionType;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryTests {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";
	private static final User OWNER = new User("Synthetic Owner", "owner@example.test", ENCODED_FIXTURE);
	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@ParameterizedTest
	@EnumSource(TransactionType.class)
	void acceptsBothTypesAndLeavesOptionalMetadataUnset(TransactionType type) {
		var category = new Category(OWNER, "General", type);

		assertThat(category.getUser()).isSameAs(OWNER);
		assertThat(category.getType()).isEqualTo(type);
		assertThat(category.getColor()).isNull();
		assertThat(category.getIcon()).isNull();
		assertThat(VALIDATORS.getValidator().validate(category)).isEmpty();
	}

	@Test
	void normalizesNameAndColorAndAcceptsLucideStyleIcon() {
		var category = new Category(OWNER, "\t Shopping \n", TransactionType.EXPENSE, "#aB12fC", "shopping-bag");

		assertThat(category.getName()).isEqualTo("Shopping");
		assertThat(category.getColor()).isEqualTo("#AB12FC");
		assertThat(category.getIcon()).isEqualTo("shopping-bag");
		assertThat(VALIDATORS.getValidator().validate(category)).isEmpty();
	}

	@ParameterizedTest(name = "rejects invalid {0}")
	@MethodSource("invalidCategories")
	void rejectsInvalidFields(String field, Category category) {
		assertThat(VALIDATORS.getValidator().validate(category))
				.extracting(violation -> violation.getPropertyPath().toString())
				.containsOnly(field);
	}

	private static Stream<Arguments> invalidCategories() {
		return Stream.of(
				Arguments.of("user", new Category(null, "General", TransactionType.INCOME)),
				Arguments.of("name", new Category(OWNER, null, TransactionType.INCOME)),
				Arguments.of("name", new Category(OWNER, " \t\n", TransactionType.INCOME)),
				Arguments.of("name", new Category(OWNER, "x".repeat(81), TransactionType.INCOME)),
				Arguments.of("type", new Category(OWNER, "General", null)),
				Arguments.of("color", new Category(OWNER, "General", TransactionType.INCOME, "#00GG00", null)),
				Arguments.of("color", new Category(OWNER, "General", TransactionType.INCOME, "AABBCC", null)),
				Arguments.of("color", new Category(OWNER, "General", TransactionType.INCOME, "#ABC", null)),
				Arguments.of("icon", new Category(OWNER, "General", TransactionType.INCOME, null, "<svg>")),
				Arguments.of("icon", new Category(OWNER, "General", TransactionType.INCOME, null, "Shopping-Bag")),
				Arguments.of("icon", new Category(OWNER, "General", TransactionType.INCOME, null, " ")),
				Arguments.of("icon", new Category(OWNER, "General", TransactionType.INCOME, null, "x".repeat(61))));
	}

	@Test
	void excludesOwnerFromJsonAndToString() {
		var category = new Category(OWNER, "General", TransactionType.INCOME, null, "wallet");
		String json = JsonMapper.builder().build().writeValueAsString(category);

		assertThat(json).contains("General", "wallet").doesNotContain("\"user\"", OWNER.getEmail(), ENCODED_FIXTURE);
		assertThat(category.toString()).doesNotContain(OWNER.toString(), OWNER.getEmail(), ENCODED_FIXTURE);
	}
}
