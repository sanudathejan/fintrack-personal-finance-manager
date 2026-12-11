package com.fintrack.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.fintrack.entity.Account;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.SavingsContribution;
import com.fintrack.entity.SavingsGoal;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static com.fintrack.enums.TransactionType.EXPENSE;
import static com.fintrack.enums.TransactionType.INCOME;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Transactional
class PostgreSqlRepositoryIntegrationIT {

	private static final LocalDate JANUARY = LocalDate.of(2024, 1, 1);
	private static final LocalDate FEBRUARY = JANUARY.plusMonths(1);
	private static final LocalDate MARCH = FEBRUARY.plusMonths(1);
	private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
	private static final Comparator<UUID> UUID_DESC = Comparator.comparing(UUID::toString).reversed();

	@PersistenceContext
	private EntityManager entityManager;
	@Autowired
	private UserRepository users;
	@Autowired
	private AccountRepository accounts;
	@Autowired
	private CategoryRepository categories;
	@Autowired
	private TransactionRepository transactions;
	@Autowired
	private BudgetRepository budgets;
	@Autowired
	private SavingsGoalRepository goals;
	@Autowired
	private SavingsContributionRepository contributions;

	@Test
	void looksUpCanonicalEmailWithAnExactMatch() {
		var owner = owner();
		flushAndClear();
		assertThat(users.findByEmail(owner.getEmail())).get().extracting(User::getId).isEqualTo(owner.getId());
		assertThat(users.existsByEmail(owner.getEmail())).isTrue();
		assertThat(users.findByEmail(" " + owner.getEmail())).isEmpty();
		assertThat(users.existsByEmail(UUID.randomUUID() + "@example.test")).isFalse();
	}

	@Test
	void scopesAccountReadsAndNameChecksAndOrdersByName() {
		var owner = owner();
		var other = owner();
		var savings = persist(new Account(owner, "Travel", AccountType.SAVINGS));
		var bank = persist(new Account(owner, " \t Daily ", AccountType.BANK));
		persist(new Account(other, "External", AccountType.BANK));
		flushAndClear();

		assertThat(accounts.findByIdAndUser_Id(bank.getId(), owner.getId())).get()
				.extracting(Account::getId).isEqualTo(bank.getId());
		assertThat(accounts.findByIdAndUser_Id(bank.getId(), other.getId())).isEmpty();
		assertThat(accounts.existsByIdAndUser_Id(savings.getId(), owner.getId())).isTrue();
		assertThat(accounts.existsByIdAndUser_Id(savings.getId(), other.getId())).isFalse();
		assertThat(accounts.findAllByUser_IdOrderByNameAscIdAsc(owner.getId())).extracting(Account::getName)
				.containsExactly("Daily", "Travel");
		assertThat(accounts.findAllByUser_IdAndTypeOrderByNameAscIdAsc(owner.getId(), AccountType.BANK))
				.extracting(Account::getId).containsExactly(bank.getId());
		assertThat(accounts.existsByOwnerAndName(owner.getId(), "dAiLy")).isTrue();
		assertThat(accounts.existsByOwnerAndName(other.getId(), "DAILY")).isFalse();
	}

	@Test
	void scopesCategoriesByOwnerAndDirectionAndChecksCaseInsensitiveNames() {
		var owner = owner();
		var other = owner();
		var expense = persist(new Category(owner, " \t General ", EXPENSE));
		var income = persist(new Category(owner, "GENERAL", INCOME));
		var bills = persist(new Category(owner, "Bills", EXPENSE));
		persist(new Category(other, "General", EXPENSE));
		flushAndClear();

		assertThat(categories.findByIdAndUser_Id(expense.getId(), owner.getId())).isPresent();
		assertThat(categories.findByIdAndUser_Id(expense.getId(), other.getId())).isEmpty();
		assertThat(categories.findByIdAndUser_IdAndType(expense.getId(), owner.getId(), EXPENSE)).isPresent();
		assertThat(categories.findByIdAndUser_IdAndType(expense.getId(), owner.getId(), INCOME)).isEmpty();
		assertThat(categories.findByIdAndUser_IdAndType(expense.getId(), other.getId(), EXPENSE)).isEmpty();
		assertThat(categories.findAllByUser_IdOrderByNameAscIdAsc(owner.getId()))
				.extracting(Category::getId).containsExactlyInAnyOrder(expense.getId(), bills.getId(), income.getId());
		assertThat(categories.findAllByUser_IdAndTypeOrderByNameAscIdAsc(owner.getId(), EXPENSE))
				.extracting(Category::getId).containsExactly(bills.getId(), expense.getId());
		assertThat(categories.findAllByUser_IdAndTypeOrderByNameAscIdAsc(owner.getId(), INCOME))
				.extracting(Category::getId).containsExactly(income.getId());
		assertThat(categories.existsByOwnerAndTypeAndName(owner.getId(), INCOME, "general")).isTrue();
		assertThat(categories.existsByOwnerAndTypeAndName(owner.getId(), EXPENSE, "general")).isTrue();
		assertThat(categories.existsByOwnerAndTypeAndName(owner.getId(), INCOME, "BILLS")).isFalse();
		assertThat(categories.existsByOwnerAndTypeAndName(other.getId(), EXPENSE, "BILLS")).isFalse();
	}

	@Test
	void paginatesTransactionsStablyAndCombinesOwnerAccountCategoryTypeAndDates() {
		var ledger = ledger();
		var other = ledger();
		var bank = persist(new Account(ledger.owner(), "Bank", AccountType.BANK));
		var bills = persist(new Category(ledger.owner(), "Bills", EXPENSE));
		LocalDate leapDay = MARCH.minusDays(1);
		var first = transaction(ledger, ledger.expense(), FEBRUARY, BigDecimal.ONE);
		var leapA = transaction(ledger, ledger.expense(), leapDay, BigDecimal.ONE);
		var leapB = transaction(ledger, ledger.expense(), leapDay, BigDecimal.ONE);
		var march = transaction(ledger, ledger.expense(), MARCH, BigDecimal.ONE);
		var income = transaction(ledger, ledger.income(), leapDay, BigDecimal.ONE);
		var otherAccount = persist(new Transaction(ledger.owner(), bank, ledger.expense(), EXPENSE,
				BigDecimal.ONE, null, leapDay));
		var otherCategory = transaction(ledger, bills, leapDay, BigDecimal.ONE);
		transaction(other, other.expense(), leapDay, BigDecimal.ONE);
		flushAndClear();

		UUID ownerId = ledger.owner().getId();
		var browse = transactions.findHistory(ownerId, null, null, null, null, null, PageRequest.of(0, 2));
		assertThat(browse.getTotalElements()).isEqualTo(7);
		assertThat(browse.getTotalPages()).isEqualTo(4);
		assertThat(browse.getContent().getFirst().getId()).isEqualTo(march.getId());
		assertThat(transactions.findByIdAndUser_Id(leapA.getId(), ownerId)).isPresent();
		assertThat(transactions.findByIdAndUser_Id(leapA.getId(), other.owner().getId())).isEmpty();

		var firstPage = transactions.findHistory(ownerId, ledger.account().getId(), ledger.expense().getId(), EXPENSE,
				FEBRUARY, MARCH, PageRequest.of(0, 1));
		var secondPage = transactions.findHistory(ownerId, ledger.account().getId(), ledger.expense().getId(), EXPENSE,
				FEBRUARY, MARCH, PageRequest.of(1, 1));
		var finalPage = transactions.findHistory(ownerId, ledger.account().getId(), ledger.expense().getId(), EXPENSE,
				FEBRUARY, MARCH, PageRequest.of(2, 1));
		List<UUID> ties = Stream.of(leapA.getId(), leapB.getId()).sorted(UUID_DESC).toList();
		assertThat(firstPage.getTotalElements()).isEqualTo(3);
		assertThat(firstPage.getTotalPages()).isEqualTo(3);
		assertThat(firstPage.getContent()).extracting(Transaction::getId).containsExactly(ties.get(0));
		assertThat(secondPage.getContent()).extracting(Transaction::getId).containsExactly(ties.get(1));
		assertThat(finalPage.getContent()).extracting(Transaction::getId).containsExactly(first.getId());
		var page = PageRequest.of(0, 10);
		assertThat(transactions.findHistory(ownerId, bank.getId(), null, null, null, null, page))
				.extracting(Transaction::getId).containsExactly(otherAccount.getId());
		assertThat(transactions.findHistory(ownerId, null, bills.getId(), null, null, null, page))
				.extracting(Transaction::getId).containsExactly(otherCategory.getId());
		assertThat(transactions.findHistory(ownerId, null, null, INCOME, null, null, page))
				.extracting(Transaction::getId).containsExactly(income.getId());
		assertThat(transactions.findHistory(other.owner().getId(), ledger.account().getId(), null, null,
				null, null, page)).isEmpty();
	}

	@Test
	void handlesMonthAndYearBoundariesAndOpenIntervals() {
		var ledger = ledger();
		var december = transaction(ledger, ledger.expense(), JANUARY.minusDays(1), BigDecimal.ONE);
		var january = transaction(ledger, ledger.expense(), JANUARY, BigDecimal.ONE);
		var lastJanuary = transaction(ledger, ledger.expense(), FEBRUARY.minusDays(1), BigDecimal.ONE);
		var february = transaction(ledger, ledger.expense(), FEBRUARY, BigDecimal.ONE);
		flushAndClear();

		UUID ownerId = ledger.owner().getId();
		var page = PageRequest.of(0, 10);
		assertThat(transactions.findHistory(ownerId, null, null, null, JANUARY.minusMonths(1), JANUARY, page))
				.extracting(Transaction::getId).containsExactly(december.getId());
		assertThat(transactions.findHistory(ownerId, null, null, null, JANUARY, FEBRUARY, page))
				.extracting(Transaction::getId).containsExactly(lastJanuary.getId(), january.getId());
		assertThat(transactions.findHistory(ownerId, null, null, null, null, JANUARY, page))
				.extracting(Transaction::getId).containsExactly(december.getId());
		assertThat(transactions.findHistory(ownerId, null, null, null, FEBRUARY, null, page))
				.extracting(Transaction::getId).containsExactly(february.getId());
	}

	@Test
	void sumsTransactionsWithExactDecimalsAndOwnerTypeAndIntervalScope() {
		var ledger = ledger();
		var other = ledger();
		var bills = persist(new Category(ledger.owner(), "Bills", EXPENSE));
		transaction(ledger, ledger.expense(), FEBRUARY, MAX_AMOUNT);
		transaction(ledger, ledger.expense(), MARCH.minusDays(1), new BigDecimal("0.02"));
		transaction(ledger, ledger.expense(), MARCH, new BigDecimal("3.50"));
		transaction(ledger, bills, FEBRUARY.plusDays(1), new BigDecimal("1.20"));
		transaction(ledger, ledger.income(), FEBRUARY, new BigDecimal("25.75"));
		transaction(other, other.expense(), FEBRUARY, new BigDecimal("11.00"));
		flushAndClear();

		UUID ownerId = ledger.owner().getId();
		UUID accountId = ledger.account().getId();
		UUID categoryId = ledger.expense().getId();
		assertThat(transactions.sumByAccountAndType(ownerId, accountId, EXPENSE))
				.isEqualByComparingTo("100000000000000004.71");
		assertThat(transactions.sumByAccountAndType(ownerId, accountId, INCOME)).isEqualByComparingTo("25.75");
		assertThat(transactions.sumByCategoryAndTypeInRange(ownerId, categoryId, EXPENSE, FEBRUARY, MARCH))
				.isEqualByComparingTo("100000000000000000.01");
		assertThat(transactions.sumByCategoryAndTypeInRange(ownerId, ledger.income().getId(), INCOME, FEBRUARY, MARCH))
				.isEqualByComparingTo("25.75");
		assertThat(transactions.sumByTypeInRange(ownerId, EXPENSE, FEBRUARY, MARCH))
				.isEqualByComparingTo("100000000000000001.21");
		assertThat(transactions.sumByTypeInRange(ownerId, INCOME, FEBRUARY, MARCH)).isEqualByComparingTo("25.75");
		assertThat(transactions.sumByTypeInRange(other.owner().getId(), EXPENSE, FEBRUARY, MARCH))
				.isEqualByComparingTo("11.00");
		assertThat(transactions.sumByTypeInRange(ownerId, EXPENSE, JANUARY, FEBRUARY)).isZero();
		assertThat(transactions.sumByAccountAndType(other.owner().getId(), accountId, EXPENSE)).isZero();
		assertThat(transactions.sumByCategoryAndTypeInRange(other.owner().getId(), categoryId, EXPENSE, FEBRUARY, MARCH))
				.isZero();
		assertThat(accounts.findByIdAndUser_Id(accountId, ownerId)).get().extracting(Account::getOpeningBalance)
				.isEqualTo(new BigDecimal("32.50"));
	}

	@Test
	void scopesBudgetsByOwnerMonthAndCategory() {
		var ledger = ledger();
		var other = ledger();
		var january = persist(new Budget(ledger.owner(), ledger.expense(), BigDecimal.ONE, JANUARY));
		var february = persist(new Budget(ledger.owner(), ledger.expense(), BigDecimal.TEN, FEBRUARY.plusDays(10)));
		persist(new Budget(other.owner(), other.expense(), BigDecimal.ONE, FEBRUARY));
		flushAndClear();

		UUID ownerId = ledger.owner().getId();
		UUID categoryId = ledger.expense().getId();
		assertThat(budgets.findByIdAndUser_Id(february.getId(), ownerId)).get()
				.extracting(Budget::getMonth).isEqualTo(FEBRUARY);
		assertThat(budgets.findByIdAndUser_Id(february.getId(), other.owner().getId())).isEmpty();
		assertThat(budgets.findAllByUser_IdOrderByMonthDescIdAsc(ownerId))
				.extracting(Budget::getId).containsExactly(february.getId(), january.getId());
		assertThat(budgets.findAllByUser_IdAndMonthOrderByIdAsc(ownerId, FEBRUARY))
				.extracting(Budget::getId).containsExactly(february.getId());
		assertThat(budgets.findAllByUser_IdAndMonthOrderByIdAsc(ownerId, FEBRUARY.plusDays(10))).isEmpty();
		assertThat(budgets.findByUser_IdAndCategory_IdAndMonth(ownerId, categoryId, FEBRUARY)).get()
				.extracting(Budget::getId).isEqualTo(february.getId());
		assertThat(budgets.existsByUser_IdAndCategory_IdAndMonth(ownerId, categoryId, FEBRUARY)).isTrue();
		assertThat(budgets.existsByUser_IdAndCategory_IdAndMonth(ownerId, categoryId, MARCH)).isFalse();
		assertThat(budgets.findByUser_IdAndCategory_IdAndMonth(other.owner().getId(), categoryId, FEBRUARY)).isEmpty();
	}

	@Test
	void findsHistoricalAndRepeatedGoalsInStableOwnerPages() {
		var owner = owner();
		var other = owner();
		var first = persist(new SavingsGoal(owner, "Holiday", BigDecimal.TEN, JANUARY.minusYears(20)));
		var second = persist(new SavingsGoal(owner, "Holiday", BigDecimal.TEN, null));
		persist(new SavingsGoal(other, "Holiday", BigDecimal.TEN, null));
		flushAndClear();

		assertThat(goals.findByIdAndUser_Id(first.getId(), owner.getId())).get()
				.extracting(SavingsGoal::getDeadline).isEqualTo(JANUARY.minusYears(20));
		assertThat(goals.findByIdAndUser_Id(first.getId(), other.getId())).isEmpty();
		assertThat(goals.existsByIdAndUser_Id(second.getId(), owner.getId())).isTrue();
		assertThat(goals.existsByIdAndUser_Id(second.getId(), other.getId())).isFalse();
		// PostgreSQL uses transaction time for both fixture rows, so the UUID resolves the tie.
		assertThat(first.getCreatedAt()).isEqualTo(second.getCreatedAt());
		List<UUID> expected = Stream.of(first.getId(), second.getId()).sorted(UUID_DESC).toList();
		var firstPage = goals.findAllByUser_IdOrderByCreatedAtDescIdDesc(owner.getId(), PageRequest.of(0, 1));
		var secondPage = goals.findAllByUser_IdOrderByCreatedAtDescIdDesc(owner.getId(), PageRequest.of(1, 1));
		assertThat(firstPage.getTotalElements()).isEqualTo(2);
		assertThat(firstPage.getTotalPages()).isEqualTo(2);
		assertThat(firstPage.getContent()).extracting(SavingsGoal::getId).containsExactly(expected.get(0));
		assertThat(secondPage.getContent()).extracting(SavingsGoal::getId).containsExactly(expected.get(1));
	}

	@Test
	void scopesContributionPagesAndSumsThroughTheGoalOwner() {
		var owner = owner();
		var other = owner();
		var goal = persist(new SavingsGoal(owner, "Reserve", BigDecimal.TEN, null));
		var anotherGoal = persist(new SavingsGoal(owner, "Reserve", BigDecimal.TEN, null));
		var otherGoal = persist(new SavingsGoal(other, "Reserve", BigDecimal.TEN, null));
		var a = persist(new SavingsContribution(goal, MAX_AMOUNT, FEBRUARY));
		var b = persist(new SavingsContribution(goal, MAX_AMOUNT, FEBRUARY));
		var earlier = persist(new SavingsContribution(goal, new BigDecimal("0.05"), JANUARY));
		persist(new SavingsContribution(anotherGoal, BigDecimal.ONE, FEBRUARY));
		persist(new SavingsContribution(otherGoal, new BigDecimal("2.00"), FEBRUARY));
		flushAndClear();

		UUID ownerId = owner.getId();
		assertThat(contributions.findByIdAndGoal_User_Id(a.getId(), ownerId)).isPresent();
		assertThat(contributions.findByIdAndGoal_User_Id(a.getId(), other.getId())).isEmpty();
		assertThat(contributions.existsByIdAndGoal_User_Id(b.getId(), ownerId)).isTrue();
		assertThat(contributions.existsByIdAndGoal_User_Id(b.getId(), other.getId())).isFalse();
		List<UUID> ties = Stream.of(a.getId(), b.getId()).sorted(UUID_DESC).toList();
		var first = contributions.findAllByGoal_IdAndGoal_User_IdOrderByContributionDateDescIdDesc(
				goal.getId(), ownerId, PageRequest.of(0, 2));
		var second = contributions.findAllByGoal_IdAndGoal_User_IdOrderByContributionDateDescIdDesc(
				goal.getId(), ownerId, PageRequest.of(1, 2));
		assertThat(first.getTotalElements()).isEqualTo(3);
		assertThat(first.getTotalPages()).isEqualTo(2);
		assertThat(first.getContent()).extracting(SavingsContribution::getId).containsExactlyElementsOf(ties);
		assertThat(first.getContent()).extracting(SavingsContribution::getAmount).containsExactly(MAX_AMOUNT, MAX_AMOUNT);
		assertThat(second.getContent()).extracting(SavingsContribution::getId).containsExactly(earlier.getId());
		assertThat(contributions.findAllByGoal_IdAndGoal_User_IdOrderByContributionDateDescIdDesc(
				goal.getId(), other.getId(), PageRequest.of(0, 2))).isEmpty();
		assertThat(contributions.sumByGoalAndOwner(goal.getId(), ownerId)).isEqualByComparingTo("200000000000000000.03");
		assertThat(contributions.sumByGoalAndOwner(goal.getId(), other.getId())).isZero();
		assertThat(contributions.sumByGoalAndOwner(UUID.randomUUID(), ownerId)).isZero();
		assertThat(contributions.sumByGoalAndOwner(anotherGoal.getId(), ownerId)).isEqualByComparingTo("1.00");
		assertThat(goals.findByIdAndUser_Id(goal.getId(), ownerId)).get()
				.extracting(SavingsGoal::getTargetAmount).isEqualTo(new BigDecimal("10.00"));
	}

	private User owner() {
		return persist(new User("Synthetic repository owner", UUID.randomUUID() + "@example.test",
				"synthetic-encoded-fixture"));
	}

	private Ledger ledger() {
		var owner = owner();
		return new Ledger(owner,
				persist(new Account(owner, "Checking", AccountType.BANK, new BigDecimal("32.50"))),
				persist(new Category(owner, "Groceries", EXPENSE)), persist(new Category(owner, "Salary", INCOME)));
	}

	private Transaction transaction(Ledger ledger, Category category, LocalDate date, BigDecimal amount) {
		return persist(new Transaction(ledger.owner(), ledger.account(), category, category.getType(), amount, null, date));
	}

	private <T> T persist(T entity) {
		entityManager.persist(entity);
		return entity;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}

	private record Ledger(User owner, Account account, Category expense, Category income) {
	}
}
