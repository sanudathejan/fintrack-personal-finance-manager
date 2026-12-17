package com.fintrack;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.LedgerDtos.*;
import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import com.fintrack.service.AuthService;
import com.fintrack.service.LedgerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Transactional
class PostgreSqlLedgerServiceIT {
	private static final LocalDate DATE = LocalDate.of(2026, 3, 1);

	@Autowired
	private AuthService auth;
	@Autowired
	private LedgerService ledger;

	@Test
	void validatesCrudOwnershipDefaultsFiltersAndPrecision() {
		UUID owner = register();
		UUID outsider = register();
		assertThat(ledger.categories(owner, TransactionType.EXPENSE)).hasSize(9);
		assertThat(ledger.categories(owner, TransactionType.INCOME)).hasSize(5);
		var account = ledger.createAccount(owner, new AccountInput(" Daily ", AccountType.CASH,
				new BigDecimal("-12.34")));
		var category = ledger.createCategory(owner, categoryInput("Project expense", TransactionType.EXPENSE));
		assertThat(ledger.accountById(owner, account.id()).openingBalance()).isEqualTo("-12.34");
		assertThat(ledger.accounts(owner, AccountType.BANK)).isEmpty();
		assertThat(ledger.accounts(outsider, null)).isEmpty();
		assertThatThrownBy(() -> ledger.accountById(outsider, account.id())).isInstanceOf(ApiFailure.class);
		assertThatThrownBy(() -> ledger.updateCategory(outsider, category.id(), categoryInput("Other", TransactionType.EXPENSE)))
				.isInstanceOf(ApiFailure.class);
		assertThatThrownBy(() -> ledger.createAccount(owner, new AccountInput("daily", AccountType.CASH, null)))
				.isInstanceOf(ApiFailure.class);
		assertThatThrownBy(() -> ledger.createCategory(owner, categoryInput("project expense", TransactionType.EXPENSE)))
				.isInstanceOf(ApiFailure.class);
		assertThatThrownBy(() -> ledger.createTransaction(owner, new TransactionInput(account.id(), category.id(),
				TransactionType.INCOME, BigDecimal.ONE, null, DATE))).isInstanceOf(ApiFailure.class);

		var first = ledger.createTransaction(owner, input(account.id(), category.id(), "25.55", "Project 100%", DATE));
		var second = ledger.createTransaction(owner, input(account.id(), category.id(), "10.01", "PROJECT 100%", DATE));
		ledger.createTransaction(owner, input(account.id(), category.id(), "8.10", "Project 100%", DATE.plusDays(1)));
		var page = ledger.history(owner, account.id(), category.id(), TransactionType.EXPENSE, DATE, DATE.plusDays(1),
				"100%", 0, 1, "amount,asc");
		assertThat(page.totalItems()).isEqualTo(2);
		assertThat(page.totalPages()).isEqualTo(2);
		assertThat(page.items()).extracting(TransactionView::id).containsExactly(second.id());
		assertThat(ledger.history(outsider, null, null, null, null, null, null, 0, 20, "transactionDate,desc")
				.items()).isEmpty();
		assertThat(ledger.history(owner, null, null, null, DATE, DATE.plusDays(1), "%not-a-wildcard%", 0, 20,
				"transactionDate,desc").totalItems()).isZero();
		assertThatThrownBy(() -> ledger.deleteTransaction(outsider, first.id())).isInstanceOf(ApiFailure.class);
		var revised = ledger.updateTransaction(owner, first.id(), input(account.id(), category.id(), "24.00", null, DATE));
		assertThat(revised.createdAt()).isEqualTo(first.createdAt());
		assertThat(revised.amount()).isEqualTo("24.00");
		ledger.deleteTransaction(owner, first.id());
		assertThatThrownBy(() -> ledger.transactionById(owner, first.id())).isInstanceOf(ApiFailure.class);
		assertThat(ledger.updateAccount(owner, account.id(), new AccountInput("Checking", AccountType.BANK, null)).name())
				.isEqualTo("Checking");
		assertThat(ledger.updateCategory(owner, category.id(), categoryInput("Edited", TransactionType.EXPENSE)).color())
				.isEqualTo("#AABBCC");
		var unused = ledger.createAccount(owner, new AccountInput("Unused", AccountType.BANK, null));
		ledger.deleteAccount(owner, unused.id());
		var spare = ledger.createCategory(owner, categoryInput("Spare", TransactionType.INCOME));
		ledger.deleteCategory(owner, spare.id());
	}

	@Test
	void retainsReferencedAccount() {
		UUID owner = register();
		var account = ledger.createAccount(owner, new AccountInput("Cash", AccountType.CASH, null));
		var category = ledger.categories(owner, TransactionType.EXPENSE).getFirst();
		ledger.createTransaction(owner, input(account.id(), category.id(), "1.00", null, DATE));
		assertThatThrownBy(() -> ledger.deleteAccount(owner, account.id()))
				.isInstanceOfSatisfying(ApiFailure.class, error -> assertThat(error.status().value()).isEqualTo(409));
	}

	private UUID register() {
		return auth.register(new RegisterRequest("Synthetic ledger owner", UUID.randomUUID() + "@example.test",
				" synthetic ledger password ")).id();
	}

	private CategoryInput categoryInput(String name, TransactionType type) {
		return new CategoryInput(name, type, "#aabbcc", "shopping-bag");
	}

	private TransactionInput input(UUID account, UUID category, String amount, String description, LocalDate date) {
		return new TransactionInput(account, category, TransactionType.EXPENSE, new BigDecimal(amount), description, date);
	}
}
