package com.fintrack.dto;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import com.fintrack.enums.TransactionType;

public final class InsightDtos {
	private InsightDtos() {
	}

	public record Totals(String income, String expenses, String netCashFlow) {
	}

	public record MonthlyPoint(YearMonth month, String income, String expenses, String netCashFlow) {
	}

	public record MonthlyAnalytics(LocalDate from, LocalDate to, String currency, List<MonthlyPoint> months) {
	}

	public record CategoryAmount(UUID categoryId, String categoryName, String amount) {
	}

	public record CategoryAnalytics(LocalDate from, LocalDate to, TransactionType type, String currency,
			List<CategoryAmount> categories) {
	}

	public record Dashboard(YearMonth month, String currency, String totalAccountBalance, Totals period,
			List<LedgerDtos.TransactionView> recentTransactions, List<LedgerDtos.AccountView> accounts,
			List<PlanningDtos.BudgetView> budgets, LedgerDtos.PageView<PlanningDtos.GoalView> goals) {
	}
}
