package com.fintrack.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.InsightDtos.*;
import com.fintrack.dto.LedgerDtos.AccountView;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.fintrack.service.LedgerService.money;

@Service
@Transactional(readOnly = true)
public class InsightsService {
	private final TransactionRepository transactions;
	private final UserRepository users;
	private final LedgerService ledger;
	private final PlanningService planning;
	private final Clock clock;

	public InsightsService(TransactionRepository transactions, UserRepository users, LedgerService ledger,
			PlanningService planning, Clock clock) {
		this.transactions = transactions;
		this.users = users;
		this.ledger = ledger;
		this.planning = planning;
		this.clock = clock;
	}

	public MonthlyAnalytics monthly(UUID owner, LocalDate from, LocalDate to) {
		var range = range(from, to, 12, 24);
		Map<YearMonth, Map<TransactionType, BigDecimal>> totals = new HashMap<>();
		for (var row : transactions.monthlyTotals(owner, range.from(), range.to())) {
			var month = YearMonth.of(row.getBusinessYear(), row.getBusinessMonth());
			totals.computeIfAbsent(month, key -> new java.util.EnumMap<>(TransactionType.class))
					.put(row.getType(), row.getAmount());
		}
		var months = new ArrayList<MonthlyPoint>();
		for (var month = YearMonth.from(range.from()); month.atDay(1).isBefore(range.to()); month = month.plusMonths(1)) {
			var values = totals.getOrDefault(month, Map.of());
			var income = values.getOrDefault(TransactionType.INCOME, BigDecimal.ZERO);
			var expenses = values.getOrDefault(TransactionType.EXPENSE, BigDecimal.ZERO);
			months.add(new MonthlyPoint(month, money(income), money(expenses), money(income.subtract(expenses))));
		}
		return new MonthlyAnalytics(range.from(), range.to(), currency(owner), months);
	}

	public CategoryAnalytics categories(UUID owner, TransactionType type, LocalDate from, LocalDate to) {
		var range = range(from, to, 1, 24);
		var rows = transactions.categoryTotals(owner, type, range.from(), range.to()).stream()
				.map(row -> new CategoryAmount(row.getCategoryId(), row.getCategoryName(), money(row.getAmount()))).toList();
		return new CategoryAnalytics(range.from(), range.to(), type, currency(owner), rows);
	}

	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Dashboard dashboard(UUID owner, YearMonth requestedMonth) {
		YearMonth month = requestedMonth == null ? YearMonth.now(clock) : requestedMonth;
		LocalDate from = month.atDay(1);
		LocalDate to = month.plusMonths(1).atDay(1);
		LedgerService.validateRange(from, to);
		var accounts = ledger.accounts(owner, null);
		BigDecimal balance = accounts.stream().map(AccountView::balance).map(BigDecimal::new)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		return new Dashboard(month, currency(owner), money(balance), totals(owner, from, to),
				ledger.history(owner, null, null, null, from, to, null, 0, 10, "transactionDate,desc").items(),
				accounts, planning.budgets(owner, month), planning.goals(owner, 0, 20));
	}

	Totals totals(UUID owner, LocalDate from, LocalDate to) {
		var income = transactions.sumByTypeInRange(owner, TransactionType.INCOME, from, to);
		var expenses = transactions.sumByTypeInRange(owner, TransactionType.EXPENSE, from, to);
		return new Totals(money(income), money(expenses), money(income.subtract(expenses)));
	}

	String currency(UUID owner) {
		return users.findById(owner).orElseThrow(() -> ApiFailure.missing("User")).getCurrency();
	}

	Period range(LocalDate from, LocalDate to, int defaults, int maxMonths) {
		if (from == null && to == null) {
			to = YearMonth.now(clock).plusMonths(1).atDay(1);
			from = to.minusMonths(defaults);
		}
		if (from == null || to == null) {
			throw ApiFailure.badRequest("Provide both from and to dates");
		}
		LedgerService.validateRange(from, to);
		if (ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(to.minusDays(1))) >= maxMonths) {
			throw ApiFailure.badRequest("Date range spans too many calendar months");
		}
		return new Period(from, to);
	}

	record Period(LocalDate from, LocalDate to) {
	}
}
