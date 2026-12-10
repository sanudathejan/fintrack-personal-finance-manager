package com.fintrack.entity;

import java.math.BigDecimal;
import java.util.stream.Stream;

import com.fintrack.enums.AccountType;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class AccountTests {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";
	private static final User OWNER = new User("Synthetic Owner", "owner@example.test", ENCODED_FIXTURE);
	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@ParameterizedTest
	@EnumSource(AccountType.class)
	void acceptsEachAccountTypeWithDefaultZeroBalance(AccountType type) {
		var account = new Account(OWNER, "Daily account", type);

		assertThat(account.getUser()).isSameAs(OWNER);
		assertThat(account.getType()).isEqualTo(type);
		assertThat(account.getOpeningBalance()).isEqualByComparingTo("0.00");
		assertThat(account.getOpeningBalance().scale()).isEqualTo(2);
		assertThat(VALIDATORS.getValidator().validate(account)).isEmpty();
	}

	@Test
	void stripsSurroundingWhitespaceFromName() {
		var account = new Account(OWNER, "\t Daily account \n", AccountType.CASH);

		assertThat(account.getName()).isEqualTo("Daily account");
	}

	@ParameterizedTest
	@ValueSource(strings = {"0.00", "-25.17", "0.10", "99999999999999999.99"})
	void acceptsExactSignedOpeningBalances(String amount) {
		var account = new Account(OWNER, "Checking", AccountType.BANK, new BigDecimal(amount));

		assertThat(account.getOpeningBalance()).isEqualByComparingTo(amount);
		assertThat(VALIDATORS.getValidator().validate(account)).isEmpty();
	}

	@ParameterizedTest(name = "rejects invalid {0}")
	@MethodSource("invalidAccounts")
	void rejectsInvalidFields(String field, Account account) {
		assertThat(VALIDATORS.getValidator().validate(account))
				.extracting(violation -> violation.getPropertyPath().toString())
				.containsOnly(field);
	}

	private static Stream<Arguments> invalidAccounts() {
		return Stream.of(
				Arguments.of("user", new Account(null, "Checking", AccountType.BANK)),
				Arguments.of("type", new Account(OWNER, "Checking", null)),
				Arguments.of("name", new Account(OWNER, " \t\n", AccountType.BANK)),
				Arguments.of("name", new Account(OWNER, "x".repeat(101), AccountType.BANK)),
				Arguments.of("openingBalance", new Account(OWNER, "Checking", AccountType.BANK, null)),
				Arguments.of("openingBalance", new Account(OWNER, "Checking", AccountType.BANK, new BigDecimal("100000000000000000.00"))),
				Arguments.of("openingBalance", new Account(OWNER, "Checking", AccountType.BANK, new BigDecimal("1.001"))));
	}

	@Test
	void excludesTheOwnerFromJsonAndToString() {
		var account = new Account(OWNER, "Daily account", AccountType.CASH);
		String json = JsonMapper.builder().build().writeValueAsString(account);

		assertThat(json).contains("Daily account").doesNotContain("\"user\"", OWNER.getEmail(), ENCODED_FIXTURE);
		assertThat(account.toString()).doesNotContain(OWNER.getEmail(), ENCODED_FIXTURE, OWNER.toString());
	}
}
