package com.fintrack;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.LedgerDtos.AccountInput;
import com.fintrack.dto.LedgerDtos.CategoryView;
import com.fintrack.dto.LedgerDtos.TransactionInput;
import com.fintrack.dto.PlanningDtos.BudgetInput;
import com.fintrack.dto.PlanningDtos.BudgetStatus;
import com.fintrack.dto.PlanningDtos.ContributionInput;
import com.fintrack.dto.PlanningDtos.GoalInput;
import com.fintrack.dto.PlanningDtos.GoalStatus;
import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import com.fintrack.service.AuthService;
import com.fintrack.service.InsightsService;
import com.fintrack.service.LedgerService;
import com.fintrack.service.PlanningService;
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
class PostgreSqlInsightsIT {
	private static final YearMonth MONTH = YearMonth.of(2024, 2);
	private static final LocalDate LEAP_DAY = MONTH.atEndOfMonth();

	@Autowired private AuthService auth;
	@Autowired private LedgerService ledger;
	@Autowired private PlanningService planning;
	@Autowired private InsightsService insights;

	@Test
	void calculatesBalancesBudgetsAndPeriodTotalsFromCurrentTransactions() {
		UUID owner = owner();
		UUID other = owner();
		var account = ledger.createAccount(owner, new AccountInput("Daily", AccountType.BANK, new BigDecimal("12.05")));
		var expense = category(owner, TransactionType.EXPENSE);
		var income = category(owner, TransactionType.INCOME);
		var budget = planning.createBudget(owner, new BudgetInput(expense.id(), MONTH, new BigDecimal("10.01")));
		assertThat(budget.status()).isEqualTo(BudgetStatus.ON_TRACK);
		assertThatThrownBy(() -> planning.createBudget(owner, new BudgetInput(income.id(), MONTH, BigDecimal.ONE)))
				.isInstanceOf(ApiFailure.class);
		assertThatThrownBy(() -> planning.createBudget(owner, new BudgetInput(expense.id(), MONTH, BigDecimal.ONE)))
				.isInstanceOf(ApiFailure.class);

		ledger.createTransaction(owner, transaction(account.id(), income, "34.22", LEAP_DAY));
		var spending = ledger.createTransaction(owner, transaction(account.id(), expense, "11.06", LEAP_DAY));
		ledger.createTransaction(owner, transaction(account.id(), expense, "2.19", LEAP_DAY.plusDays(1)));
		var view = planning.budgets(owner, MONTH).getFirst();
		assertThat(view.status()).isEqualTo(BudgetStatus.OVER_BUDGET);
		assertThat(view.usedAmount()).isEqualTo("11.06");
		assertThat(view.remainingAmount()).isEqualTo("-1.05");
		assertThat(view.utilizationPercent()).isEqualTo("110.49");
		assertThat(planning.budgets(other, MONTH)).isEmpty();
		assertThatThrownBy(() -> planning.deleteBudget(other, budget.id())).isInstanceOf(ApiFailure.class);
		assertThat(ledger.accounts(owner, null).getFirst().balance()).isEqualTo("33.02");

		var dashboard = insights.dashboard(owner, MONTH);
		assertThat(dashboard.totalAccountBalance()).isEqualTo("33.02");
		assertThat(dashboard.period().netCashFlow()).isEqualTo("23.16");
		assertThat(dashboard.recentTransactions()).hasSize(2);
		assertThat(insights.dashboard(other, MONTH).period().income()).isEqualTo("0.00");
		var monthly = insights.monthly(owner, MONTH.minusMonths(1).atDay(1), MONTH.plusMonths(1).atDay(1));
		assertThat(monthly.months()).hasSize(2);
		assertThat(monthly.months().getFirst().netCashFlow()).isEqualTo("0.00");
		assertThat(monthly.months().getLast().expenses()).isEqualTo("11.06");
		assertThat(insights.categories(owner, TransactionType.EXPENSE, MONTH.atDay(1), LEAP_DAY.plusDays(1))
				.categories().getFirst().amount()).isEqualTo("11.06");

		ledger.updateTransaction(owner, spending.id(), transaction(account.id(), expense, "10.01", LEAP_DAY));
		assertThat(planning.budgetById(owner, budget.id()).status()).isEqualTo(BudgetStatus.LIMIT_REACHED);
		ledger.deleteTransaction(owner, spending.id());
		assertThat(ledger.accountById(owner, account.id()).balance()).isEqualTo("44.08");
		assertThat(planning.updateBudget(owner, budget.id(), new BudgetInput(expense.id(), MONTH, BigDecimal.ONE))
				.amount()).isEqualTo("1.00");
		planning.deleteBudget(owner, budget.id());
		assertThat(planning.budgets(owner, MONTH)).isEmpty();
	}

	@Test
	void savingsUsesNestedOwnershipAndExactDerivedProgress() {
		UUID owner = owner();
		UUID other = owner();
		var goal = planning.createGoal(owner, new GoalInput("Reserve", new BigDecimal("3.00"), LEAP_DAY));
		assertThat(goal.status()).isEqualTo(GoalStatus.OVERDUE);
		planning.addContribution(owner, goal.id(), new ContributionInput(new BigDecimal("1.00"), LEAP_DAY));
		assertThat(planning.goalById(owner, goal.id()).progressPercent()).isEqualTo("33.33");
		planning.addContribution(owner, goal.id(), new ContributionInput(new BigDecimal("2.25"), LEAP_DAY));
		var summary = planning.goals(owner, 0, 10).items().getFirst();
		assertThat(summary.savedAmount()).isEqualTo("3.25");
		assertThat(summary.remainingAmount()).isEqualTo("0.00");
		assertThat(summary.progressPercent()).isEqualTo("108.33");
		assertThat(summary.status()).isEqualTo(GoalStatus.COMPLETED);
		assertThat(planning.contributions(owner, goal.id(), 0, 1).totalItems()).isEqualTo(2);
		assertThatThrownBy(() -> planning.addContribution(other, goal.id(), new ContributionInput(BigDecimal.ONE, LEAP_DAY)))
				.isInstanceOf(ApiFailure.class);
		assertThatThrownBy(() -> planning.deleteGoal(owner, goal.id())).isInstanceOf(ApiFailure.class);
		assertThat(planning.updateGoal(owner, goal.id(), new GoalInput("Reserve", new BigDecimal("5.00"), null))
				.status()).isEqualTo(GoalStatus.IN_PROGRESS);
		assertThat(ledger.accounts(owner, null)).isEmpty();
		assertThat(insights.dashboard(owner, MONTH).period().expenses()).isEqualTo("0.00");
		var unused = planning.createGoal(owner, new GoalInput("Unused", BigDecimal.ONE, null));
		planning.deleteGoal(owner, unused.id());
		assertThat(planning.goals(other, 0, 10).totalItems()).isZero();
	}

	private UUID owner() {
		return auth.register(new RegisterRequest("Synthetic insights owner", UUID.randomUUID() + "@example.test",
				" synthetic insights password ")).id();
	}

	private CategoryView category(UUID owner, TransactionType type) {
		return ledger.categories(owner, type).getFirst();
	}

	private TransactionInput transaction(UUID account, CategoryView category, String amount, LocalDate date) {
		return new TransactionInput(account, category.id(), category.type(), new BigDecimal(amount), null, date);
	}
}
