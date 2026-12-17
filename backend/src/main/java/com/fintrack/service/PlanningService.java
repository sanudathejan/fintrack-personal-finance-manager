package com.fintrack.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.LedgerDtos.PageView;
import com.fintrack.dto.PlanningDtos.*;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.SavingsContribution;
import com.fintrack.entity.SavingsGoal;
import com.fintrack.entity.User;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.BudgetRepository;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.SavingsContributionRepository;
import com.fintrack.repository.SavingsGoalRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.fintrack.service.LedgerService.money;

@Service
@Transactional(readOnly = true)
public class PlanningService {
	private static final BigDecimal NEAR_LIMIT = new BigDecimal("0.8");
	private final UserRepository users;
	private final CategoryRepository categories;
	private final BudgetRepository budgets;
	private final TransactionRepository transactions;
	private final SavingsGoalRepository goals;
	private final SavingsContributionRepository contributions;
	private final Clock clock;

	public PlanningService(UserRepository users, CategoryRepository categories, BudgetRepository budgets,
			TransactionRepository transactions, SavingsGoalRepository goals, SavingsContributionRepository contributions,
			Clock clock) {
		this.users = users;
		this.categories = categories;
		this.budgets = budgets;
		this.transactions = transactions;
		this.goals = goals;
		this.contributions = contributions;
		this.clock = clock;
	}

	public List<BudgetView> budgets(UUID owner, YearMonth month) {
		if (month != null) {
			LedgerService.validateDate(month.atDay(1));
		}
		var rows = month == null ? budgets.findAllByUser_IdOrderByMonthDescIdAsc(owner)
				: budgets.findAllByUser_IdAndMonthOrderByIdAsc(owner, month.atDay(1));
		if (rows.isEmpty()) {
			return List.of();
		}
		LocalDate firstMonth = rows.stream().map(Budget::getMonth).min(Comparator.naturalOrder()).orElseThrow();
		LocalDate lastMonth = rows.stream().map(Budget::getMonth).max(Comparator.naturalOrder()).orElseThrow();
		var usage = transactions.categoryMonthTotals(owner, TransactionType.EXPENSE, firstMonth,
				lastMonth.plusMonths(1)).stream().collect(Collectors.toMap(
						row -> new BudgetKey(row.getCategoryId(), YearMonth.of(row.getBusinessYear(), row.getBusinessMonth())),
						TransactionRepository.CategoryMonthTotal::getAmount));
		String currency = user(owner).getCurrency();
		return rows.stream().map(row -> budgetView(row, usage.getOrDefault(
				new BudgetKey(row.getCategory().getId(), YearMonth.from(row.getMonth())), BigDecimal.ZERO), currency))
				.toList();
	}

	public BudgetView budgetById(UUID owner, UUID id) {
		return budgetDetails(owner, budget(owner, id));
	}

	@Transactional
	public BudgetView createBudget(UUID owner, BudgetInput input) {
		var month = input.month().atDay(1);
		LedgerService.validateDate(month);
		var category = expenseCategory(owner, input.categoryId());
		ensureBudgetAvailable(owner, category.getId(), month, null);
		var row = budgets.saveAndFlush(new Budget(user(owner), category, input.amount(), month));
		return budgetDetails(owner, row);
	}

	@Transactional
	public BudgetView updateBudget(UUID owner, UUID id, BudgetInput input) {
		var row = budget(owner, id);
		var month = input.month().atDay(1);
		LedgerService.validateDate(month);
		var category = expenseCategory(owner, input.categoryId());
		ensureBudgetAvailable(owner, category.getId(), month, id);
		row.update(category, input.amount(), month);
		budgets.flush();
		return budgetDetails(owner, row);
	}

	@Transactional
	public void deleteBudget(UUID owner, UUID id) {
		budgets.delete(budget(owner, id));
	}

	public PageView<GoalView> goals(UUID owner, int page, int size) {
		var rows = goals.findAllByUser_IdOrderByCreatedAtDescIdDesc(owner, LedgerService.page(page, size));
		if (rows.isEmpty()) {
			return new PageView<>(List.of(), rows.getNumber(), rows.getSize(), rows.getTotalElements(),
					rows.getTotalPages());
		}
		var ids = rows.getContent().stream().map(SavingsGoal::getId).toList();
		var saved = contributions.totalsByGoal(owner, ids).stream().collect(Collectors.toMap(
				SavingsContributionRepository.GoalTotal::getGoalId, SavingsContributionRepository.GoalTotal::getAmount));
		String currency = user(owner).getCurrency();
		return PageView.of(rows.map(row -> goalView(row, saved.getOrDefault(row.getId(), BigDecimal.ZERO), currency)));
	}

	public GoalView goalById(UUID owner, UUID id) {
		return goalDetails(owner, goal(owner, id));
	}

	@Transactional
	public GoalView createGoal(UUID owner, GoalInput input) {
		LedgerService.validateDate(input.deadline());
		var user = user(owner);
		var row = goals.saveAndFlush(new SavingsGoal(user, input.name(), input.targetAmount(), input.deadline()));
		return goalView(row, BigDecimal.ZERO, user.getCurrency());
	}

	@Transactional
	public GoalView updateGoal(UUID owner, UUID id, GoalInput input) {
		LedgerService.validateDate(input.deadline());
		var row = goal(owner, id);
		row.update(input.name(), input.targetAmount(), input.deadline());
		goals.flush();
		return goalDetails(owner, row);
	}

	@Transactional
	public void deleteGoal(UUID owner, UUID id) {
		var row = goal(owner, id);
		if (contributions.existsByGoal_IdAndGoal_User_Id(id, owner)) {
			throw ApiFailure.conflict("Savings goal has contributions");
		}
		goals.delete(row);
		goals.flush();
	}

	public PageView<ContributionView> contributions(UUID owner, UUID goal, int page, int size) {
		goal(owner, goal);
		String currency = user(owner).getCurrency();
		var rows = contributions.findAllByGoal_IdAndGoal_User_IdOrderByContributionDateDescIdDesc(goal, owner,
				LedgerService.page(page, size));
		return PageView.of(rows.map(row -> contributionView(row, currency)));
	}

	@Transactional
	public ContributionView addContribution(UUID owner, UUID goal, ContributionInput input) {
		LedgerService.validateDate(input.contributionDate());
		var row = new SavingsContribution(goal(owner, goal), input.amount(), input.contributionDate());
		return contributionView(contributions.saveAndFlush(row), user(owner).getCurrency());
	}

	private BudgetView budgetDetails(UUID owner, Budget row) {
		var used = transactions.sumByCategoryAndTypeInRange(owner, row.getCategory().getId(),
				TransactionType.EXPENSE, row.getMonth(), row.getMonth().plusMonths(1));
		return budgetView(row, used, user(owner).getCurrency());
	}

	private BudgetView budgetView(Budget row, BigDecimal used, String currency) {
		BigDecimal limit = row.getAmount();
		int comparison = used.compareTo(limit);
		BudgetStatus status;
		if (comparison > 0) {
			status = BudgetStatus.OVER_BUDGET;
		} else if (comparison == 0) {
			status = BudgetStatus.LIMIT_REACHED;
		} else {
			status = used.compareTo(limit.multiply(NEAR_LIMIT)) >= 0 ? BudgetStatus.NEAR_LIMIT : BudgetStatus.ON_TRACK;
		}
		return new BudgetView(row.getId(), row.getCategory().getId(), YearMonth.from(row.getMonth()),
				money(limit), money(used), money(limit.subtract(used)), percentage(used, limit), currency, status);
	}

	private GoalView goalDetails(UUID owner, SavingsGoal goal) {
		return goalView(goal, contributions.sumByGoalAndOwner(goal.getId(), owner), user(owner).getCurrency());
	}

	private GoalView goalView(SavingsGoal row, BigDecimal saved, String currency) {
		var target = row.getTargetAmount();
		var remaining = target.subtract(saved).max(BigDecimal.ZERO);
		GoalStatus status = remaining.signum() == 0 ? GoalStatus.COMPLETED
				: row.getDeadline() != null && row.getDeadline().isBefore(LocalDate.now(clock))
						? GoalStatus.OVERDUE : GoalStatus.IN_PROGRESS;
		return new GoalView(row.getId(), row.getName(), money(target), row.getDeadline(), row.getCreatedAt(),
				money(saved), money(remaining), percentage(saved, target), currency, status);
	}

	private ContributionView contributionView(SavingsContribution row, String currency) {
		return new ContributionView(row.getId(), row.getGoal().getId(), money(row.getAmount()), currency,
				row.getContributionDate());
	}

	private static String percentage(BigDecimal part, BigDecimal total) {
		return part.movePointRight(2).divide(total, 2, RoundingMode.HALF_UP).toPlainString();
	}

	private void ensureBudgetAvailable(UUID owner, UUID category, LocalDate month, UUID currentId) {
		budgets.findByUser_IdAndCategory_IdAndMonth(owner, category, month)
				.filter(existing -> !existing.getId().equals(currentId)).ifPresent(existing -> {
					throw ApiFailure.conflict("A budget for this category and month already exists");
				});
	}

	private Category expenseCategory(UUID owner, UUID categoryId) {
		var category = categories.findByIdAndUser_Id(categoryId, owner).orElseThrow(() -> ApiFailure.missing("Category"));
		if (category.getType() != TransactionType.EXPENSE) {
			throw ApiFailure.badRequest("A budget requires an expense category");
		}
		return category;
	}

	private Budget budget(UUID owner, UUID id) {
		return budgets.findByIdAndUser_Id(id, owner).orElseThrow(() -> ApiFailure.missing("Budget"));
	}

	private SavingsGoal goal(UUID owner, UUID id) {
		return goals.findByIdAndUser_Id(id, owner).orElseThrow(() -> ApiFailure.missing("Savings goal"));
	}

	private User user(UUID owner) {
		return users.findById(owner).orElseThrow(() -> ApiFailure.missing("User"));
	}

	private record BudgetKey(UUID categoryId, YearMonth month) {
	}
}
