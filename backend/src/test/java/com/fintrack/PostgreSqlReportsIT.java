package com.fintrack;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.LedgerDtos.AccountInput;
import com.fintrack.dto.LedgerDtos.CategoryInput;
import com.fintrack.dto.LedgerDtos.TransactionInput;
import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import com.fintrack.service.AuthService;
import com.fintrack.service.LedgerService;
import com.fintrack.service.ReportService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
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
class PostgreSqlReportsIT {
	private static final LocalDate START = LocalDate.of(2026, 2, 1);
	private static final LocalDate END = START.plusMonths(1);

	@Autowired private AuthService auth;
	@Autowired private LedgerService ledger;
	@Autowired private ReportService reports;

	@Test
	void createsExactCsvAndParseablePdfForOnlyTheRequestedOwnerAndPeriod() throws Exception {
		UUID owner = owner();
		UUID other = owner();
		add(owner, "Groceries 🌿", "3.75", "=1+1, \"synthetic\"\nnext", START);
		add(owner, "Outside period", "333.99", "outside", END);
		add(other, "Other owner", "999.99", "private marker", START);
		var csv = reports.csv(owner, START, END);
		var text = new String(csv.bytes(), StandardCharsets.UTF_8);
		assertThat(csv.filename()).isEqualTo("fintrack-2026-02-01-to-2026-02-28.csv");
		assertThat(text).contains("3.75", "Groceries 🌿", "\"'=1+1, \"\"synthetic\"\"\nnext\"")
				.doesNotContain("999.99", "333.99", "private marker", "password");

		var pdf = reports.pdf(owner, START, END);
		assertThat(pdf.filename()).endsWith(".pdf");
		try (var document = Loader.loadPDF(pdf.bytes())) {
			assertThat(document.getNumberOfPages()).isPositive();
			assertThat(new PDFTextStripper().getText(document).replaceAll("\\s+", " "))
					.contains("FinTrack Financial Summary", "Currency LKR", "Expenses 3.75", "Groceries", "Net cash flow -3.75")
					.doesNotContain("Other owner", "999.99", "333.99");
		}
		assertThatThrownBy(() -> reports.csv(owner, START, START.plusMonths(13))).isInstanceOf(ApiFailure.class);
		assertThatThrownBy(() -> reports.pdf(owner, START, null)).isInstanceOf(ApiFailure.class);
	}

	private UUID owner() {
		return auth.register(new RegisterRequest("Synthetic report owner", UUID.randomUUID() + "@example.test",
				" synthetic report password ")).id();
	}

	private void add(UUID owner, String name, String amount, String description, LocalDate date) {
		var account = ledger.createAccount(owner, new AccountInput(name, AccountType.CASH, null));
		var category = ledger.createCategory(owner, new CategoryInput(name, TransactionType.EXPENSE, null, null));
		ledger.createTransaction(owner, new TransactionInput(account.id(), category.id(), TransactionType.EXPENSE,
				new BigDecimal(amount), description, date));
	}
}
