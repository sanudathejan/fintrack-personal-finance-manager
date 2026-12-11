package com.fintrack.enums;

import java.util.Arrays;

import com.fintrack.entity.Account;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainEnumContractTests {

	private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
	private static final JsonMapper JSON = JsonMapper.builder().build();

	@AfterAll
	static void closeValidatorFactory() {
		VALIDATORS.close();
	}

	@Test
	void preservesCanonicalNamesAndJsonStrings() {
		assertContract(Theme.class, "LIGHT", "DARK", "SYSTEM");
		assertContract(AccountType.class, "CASH", "BANK", "SAVINGS");
		assertContract(TransactionType.class, "INCOME", "EXPENSE");
	}

	@Test
	void mapsMandatoryEntityFieldsByName() throws NoSuchFieldException {
		assertMapping(User.class, "theme", Theme.class);
		assertMapping(Account.class, "type", AccountType.class);
		assertMapping(Category.class, "type", TransactionType.class);
		assertMapping(Transaction.class, "type", TransactionType.class);
	}

	@Test
	void distinguishesDefaultThemeFromExplicitNull() {
		var defaults = new User("Synthetic Owner", "owner@example.test", "synthetic-fixture");
		var explicitNull = new User("Synthetic Owner", "owner@example.test", "synthetic-fixture", "LKR", null);

		assertThat(defaults.getTheme()).isEqualTo(Theme.SYSTEM);
		assertThat(VALIDATORS.getValidator().validateProperty(explicitNull, "theme")).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(strings = {"AUTOMATIC", "dark", "LiGhT"})
	void defaultJsonMapperRejectsUnsupportedThemeStrings(String value) {
		assertThatThrownBy(() -> JSON.readValue("\"" + value + "\"", Theme.class))
				.isInstanceOf(JacksonException.class);
	}

	@ParameterizedTest
	@CsvSource({"CRYPTO, CREDIT", "cash, expense", "Bank, Income"})
	void defaultJsonMapperRejectsUnsupportedFinancialStrings(String accountType, String transactionType) {
		assertThatThrownBy(() -> JSON.readValue("\"" + accountType + "\"", AccountType.class))
				.isInstanceOf(JacksonException.class);
		assertThatThrownBy(() -> JSON.readValue("\"" + transactionType + "\"", TransactionType.class))
				.isInstanceOf(JacksonException.class);
	}

	private static <E extends Enum<E>> void assertContract(Class<E> type, String... expectedNames) {
		assertThat(type.getEnumConstants()).extracting(Enum::name).containsExactlyInAnyOrder(expectedNames);
		for (E value : type.getEnumConstants()) {
			String json = "\"" + value.name() + "\"";
			assertThat(JSON.writeValueAsString(value)).isEqualTo(json);
			assertThat(JSON.readValue(json, type)).isSameAs(value);
		}
	}

	private static void assertMapping(Class<?> entity, String name, Class<? extends Enum<?>> enumType)
			throws NoSuchFieldException {
		var field = entity.getDeclaredField(name);
		assertThat(field.getType()).isEqualTo(enumType);
		assertThat(field.getAnnotation(Enumerated.class).value()).isEqualTo(EnumType.STRING);
		var column = field.getAnnotation(Column.class);
		assertThat(column.nullable()).isFalse();
		int longestName = Arrays.stream(enumType.getEnumConstants()).mapToInt(value -> value.name().length())
				.max().orElseThrow();
		assertThat(column.length()).isGreaterThanOrEqualTo(longestName);
		assertThat(VALIDATORS.getValidator().validateValue(entity, name, null)).hasSize(1);
	}
}
