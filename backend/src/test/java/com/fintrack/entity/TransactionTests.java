package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Stream;

import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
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

class TransactionTests {

	private static final String ENCODED_FIXTURE = "synthetic-encoded-password-fixture";
	private static final User OWNER = new User("Synthetic Owner", "owner@example.test", ENCODED_FIXTURE);
	private static final Account ACCOUNT = new Account(OWNER, "Daily account", AccountType.BANK);
	private static final Category EXPENSE = new Category(OWNER, "Expense category", TransactionType.EXPENSE);
	private static final LocalDate BUSINESS_DATE = LocalDate.of(2099, 12, 31);
	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@ParameterizedTest
	@CsvSource({"INCOME, 99999999999999999.99", "EXPENSE, 0.01"})
	void acceptsPositiveExactAmountsAndBusinessDates(TransactionType type, String amount) {
		var category = new Category(OWNER, "General", type);
		var transaction = new Transaction(OWNER, ACCOUNT, category, type, new BigDecimal(amount), null, BUSINESS_DATE);

		assertThat(transaction.getUser()).isSameAs(OWNER);
		assertThat(transaction.getAccount()).isSameAs(ACCOUNT);
		assertThat(transaction.getCategory()).isSameAs(category);
		assertThat(transaction.getType()).isEqualTo(type);
		assertThat(transaction.getAmount()).isEqualTo(new BigDecimal(amount));
		assertThat(transaction.getTransactionDate()).isEqualTo(BUSINESS_DATE);
		assertThat(VALIDATORS.getValidator().validate(transaction)).isEmpty();
	}

	@Test
	void normalizesOptionalDescriptions() {
		assertThat(expense(BigDecimal.ONE, null).getDescription()).isNull();
		assertThat(expense(BigDecimal.ONE, " \t\n").getDescription()).isNull();
		assertThat(expense(BigDecimal.ONE, " \t Lunch expense \n").getDescription()).isEqualTo("Lunch expense");
		assertThat(VALIDATORS.getValidator().validate(expense(BigDecimal.ONE, "a".repeat(500)))).isEmpty();
	}

	@ParameterizedTest(name = "rejects invalid {0}")
	@MethodSource("invalidTransactions")
	void rejectsInvalidFields(String field, Transaction transaction) {
		assertThat(VALIDATORS.getValidator().validate(transaction))
				.extracting(violation -> violation.getPropertyPath().toString())
				.containsOnly(field);
	}

	private static Stream<Arguments> invalidTransactions() {
		return Stream.of(
				Arguments.of("user", new Transaction(null, ACCOUNT, EXPENSE, TransactionType.EXPENSE, BigDecimal.ONE, null, BUSINESS_DATE)),
				Arguments.of("account", new Transaction(OWNER, null, EXPENSE, TransactionType.EXPENSE, BigDecimal.ONE, null, BUSINESS_DATE)),
				Arguments.of("category", new Transaction(OWNER, ACCOUNT, null, TransactionType.EXPENSE, BigDecimal.ONE, null, BUSINESS_DATE)),
				Arguments.of("type", new Transaction(OWNER, ACCOUNT, EXPENSE, null, BigDecimal.ONE, null, BUSINESS_DATE)),
				Arguments.of("transactionDate", new Transaction(OWNER, ACCOUNT, EXPENSE, TransactionType.EXPENSE, BigDecimal.ONE, null, null)),
				Arguments.of("amount", expense(null, null)),
				Arguments.of("amount", expense(BigDecimal.ZERO, null)),
				Arguments.of("amount", expense(new BigDecimal("-0.01"), null)),
				Arguments.of("amount", expense(new BigDecimal("100000000000000000.00"), null)),
				Arguments.of("amount", expense(new BigDecimal("1.001"), null)),
				Arguments.of("description", expense(BigDecimal.ONE, "a".repeat(501))));
	}

	@Test
	void excludesRelationshipsFromJsonAndToString() {
		var transaction = expense(new BigDecimal("10.25"), "Lunch expense");
		String json = JsonMapper.builder().build().writeValueAsString(transaction);

		assertThat(json).contains("Lunch expense", "10.25")
				.doesNotContain("\"user\"", "\"account\"", "\"category\"", OWNER.getEmail(), ENCODED_FIXTURE);
		assertThat(transaction.toString()).doesNotContain(OWNER.toString(), ACCOUNT.toString(), EXPENSE.toString(),
				OWNER.getEmail(), ENCODED_FIXTURE);
	}

	private static Transaction expense(BigDecimal amount, String description) {
		return new Transaction(OWNER, ACCOUNT, EXPENSE, TransactionType.EXPENSE, amount, description, BUSINESS_DATE);
	}
}
