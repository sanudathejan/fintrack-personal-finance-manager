package com.fintrack.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.LedgerDtos.*;
import com.fintrack.entity.Account;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.BudgetRepository;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LedgerService {
	private final UserRepository users;
	private final AccountRepository accounts;
	private final CategoryRepository categories;
	private final TransactionRepository transactions;
	private final BudgetRepository budgets;

	public LedgerService(UserRepository users, AccountRepository accounts, CategoryRepository categories,
			TransactionRepository transactions, BudgetRepository budgets) {
		this.users = users;
		this.accounts = accounts;
		this.categories = categories;
		this.transactions = transactions;
		this.budgets = budgets;
	}

	public List<AccountView> accounts(UUID owner, AccountType type) {
		String currency = user(owner).getCurrency();
		var rows = type == null ? accounts.findAllByUser_IdOrderByNameAscIdAsc(owner)
				: accounts.findAllByUser_IdAndTypeOrderByNameAscIdAsc(owner, type);
		var totals = transactions.netByAccount(owner, TransactionType.INCOME).stream()
				.collect(Collectors.toMap(TransactionRepository.AccountNet::getAccountId,
						TransactionRepository.AccountNet::getNet));
		return rows.stream().map(account -> accountView(account, currency,
				totals.getOrDefault(account.getId(), BigDecimal.ZERO))).toList();
	}

	public AccountView accountById(UUID owner, UUID id) {
		return accountView(account(owner, id), user(owner).getCurrency(), net(owner, id));
	}

	@Transactional
	public AccountView createAccount(UUID owner, AccountInput input) {
		if (accounts.existsByOwnerAndName(owner, input.name())) {
			throw ApiFailure.conflict("An account with that name already exists");
		}
		var user = user(owner);
		BigDecimal opening = input.openingBalance() == null ? BigDecimal.ZERO : input.openingBalance();
		var account = accounts.saveAndFlush(new Account(user, input.name(), input.type(), opening));
		return accountView(account, user.getCurrency(), BigDecimal.ZERO);
	}

	@Transactional
	public AccountView updateAccount(UUID owner, UUID id, AccountInput input) {
		var account = account(owner, id);
		BigDecimal opening = input.openingBalance() == null ? account.getOpeningBalance() : input.openingBalance();
		account.update(input.name(), input.type(), opening);
		accounts.flush();
		return accountView(account, user(owner).getCurrency(), net(owner, id));
	}

	@Transactional
	public void deleteAccount(UUID owner, UUID id) {
		var account = account(owner, id);
		if (transactions.existsByUser_IdAndAccount_Id(owner, id)) {
			throw ApiFailure.conflict("Account has transactions");
		}
		accounts.delete(account);
		accounts.flush();
	}

	public List<CategoryView> categories(UUID owner, TransactionType type) {
		var rows = type == null ? categories.findAllByUser_IdOrderByNameAscIdAsc(owner)
				: categories.findAllByUser_IdAndTypeOrderByNameAscIdAsc(owner, type);
		return rows.stream().map(LedgerService::categoryView).toList();
	}

	public CategoryView categoryById(UUID owner, UUID id) {
		return categoryView(category(owner, id));
	}

	@Transactional
	public CategoryView createCategory(UUID owner, CategoryInput input) {
		if (categories.existsByOwnerAndTypeAndName(owner, input.type(), input.name())) {
			throw ApiFailure.conflict("A category with that name and type already exists");
		}
		var row = new Category(user(owner), input.name(), input.type(), input.color(), input.icon());
		return categoryView(categories.saveAndFlush(row));
	}

	@Transactional
	public CategoryView updateCategory(UUID owner, UUID id, CategoryInput input) {
		var category = category(owner, id);
		if (category.getType() != input.type()) {
			throw ApiFailure.conflict("Category type is immutable");
		}
		category.updateMetadata(input.name(), input.color(), input.icon());
		categories.flush();
		return categoryView(category);
	}

	@Transactional
	public void deleteCategory(UUID owner, UUID id) {
		var category = category(owner, id);
		if (transactions.existsByUser_IdAndCategory_Id(owner, id) || budgets.existsByUser_IdAndCategory_Id(owner, id)) {
			throw ApiFailure.conflict("Category has transactions or budgets");
		}
		categories.delete(category);
		categories.flush();
	}

	public PageView<TransactionView> history(UUID owner, UUID account, UUID category, TransactionType type,
			LocalDate from, LocalDate to, String query, int page, int size, String order) {
		validateRange(from, to);
		String keyword = query == null ? "" : query.strip();
		if (keyword.length() > 100) {
			throw ApiFailure.badRequest("Search is limited to 100 characters");
		}
		var paging = paging(page, size, order);
		String currency = user(owner).getCurrency();
		var rows = order.equals("transactionDate,desc") && keyword.isEmpty()
				? transactions.findHistory(owner, account, category, type, from, to, PageRequest.of(page, size))
				: transactions.searchHistory(owner, account, category, type, from, to, keyword, paging);
		return PageView.of(rows.map(row -> transactionView(row, currency)));
	}

	public TransactionView transactionById(UUID owner, UUID id) {
		return transactionView(transaction(owner, id), user(owner).getCurrency());
	}

	@Transactional
	public TransactionView createTransaction(UUID owner, TransactionInput input) {
		validateDate(input.transactionDate());
		var user = user(owner);
		var account = account(owner, input.accountId());
		var category = categoryForType(owner, input.categoryId(), input.type());
		var row = new Transaction(user, account, category, input.type(), input.amount(), input.description(),
				input.transactionDate());
		return transactionView(transactions.saveAndFlush(row), user.getCurrency());
	}

	@Transactional
	public TransactionView updateTransaction(UUID owner, UUID id, TransactionInput input) {
		validateDate(input.transactionDate());
		var row = transaction(owner, id);
		var account = account(owner, input.accountId());
		var category = categoryForType(owner, input.categoryId(), input.type());
		row.update(account, category, input.type(), input.amount(), input.description(), input.transactionDate());
		transactions.flush();
		return transactionView(row, user(owner).getCurrency());
	}

	@Transactional
	public void deleteTransaction(UUID owner, UUID id) {
		transactions.delete(transaction(owner, id));
		transactions.flush();
	}

	static PageRequest paging(int page, int size, String order) {
		checkPage(page, size);
		Sort sort = switch (order) {
			case "transactionDate,desc" -> Sort.by(Sort.Direction.DESC, "transactionDate", "id");
			case "transactionDate,asc" -> Sort.by(Sort.Direction.ASC, "transactionDate", "id");
			case "amount,desc" -> Sort.by(Sort.Direction.DESC, "amount", "id");
			case "amount,asc" -> Sort.by(Sort.Direction.ASC, "amount", "id");
			default -> throw ApiFailure.badRequest("Unsupported transaction sort");
		};
		return PageRequest.of(page, size, sort);
	}

	static PageRequest page(int page, int size) {
		checkPage(page, size);
		return PageRequest.of(page, size);
	}

	private static void checkPage(int page, int size) {
		if (page < 0 || page > 10_000 || size < 1 || size > 100) {
			throw ApiFailure.badRequest("Page must be between 0 and 10000 and size between 1 and 100");
		}
	}

	static void validateRange(LocalDate from, LocalDate to) {
		validateDate(from);
		validateDate(to);
		if (from != null && to != null && !from.isBefore(to)) {
			throw ApiFailure.badRequest("The start date must precede the exclusive end date");
		}
	}

	static void validateDate(LocalDate date) {
		if (date != null && (date.getYear() < 1 || date.getYear() > 9999)) {
			throw ApiFailure.badRequest("Dates must use years between 0001 and 9999");
		}
	}

	static String money(BigDecimal amount) {
		return amount.setScale(2).toPlainString();
	}

	private User user(UUID owner) {
		return users.findById(owner).orElseThrow(() -> ApiFailure.missing("User"));
	}

	private Account account(UUID owner, UUID id) {
		return accounts.findByIdAndUser_Id(id, owner).orElseThrow(() -> ApiFailure.missing("Account"));
	}

	private Category category(UUID owner, UUID id) {
		return categories.findByIdAndUser_Id(id, owner).orElseThrow(() -> ApiFailure.missing("Category"));
	}

	private Category categoryForType(UUID owner, UUID id, TransactionType type) {
		var category = category(owner, id);
		if (category.getType() != type) {
			throw ApiFailure.badRequest("Category type must match transaction type");
		}
		return category;
	}

	private Transaction transaction(UUID owner, UUID id) {
		return transactions.findByIdAndUser_Id(id, owner).orElseThrow(() -> ApiFailure.missing("Transaction"));
	}

	private BigDecimal net(UUID owner, UUID account) {
		return transactions.sumByAccountAndType(owner, account, TransactionType.INCOME)
				.subtract(transactions.sumByAccountAndType(owner, account, TransactionType.EXPENSE));
	}

	private static AccountView accountView(Account account, String currency, BigDecimal net) {
		return new AccountView(account.getId(), account.getName(), account.getType(), money(account.getOpeningBalance()),
				money(account.getOpeningBalance().add(net)), currency, account.getCreatedAt());
	}

	private static CategoryView categoryView(Category category) {
		return new CategoryView(category.getId(), category.getName(), category.getType(), category.getColor(),
				category.getIcon());
	}

	static TransactionView transactionView(Transaction row, String currency) {
		return new TransactionView(row.getId(), row.getAccount().getId(), row.getCategory().getId(), row.getType(),
				money(row.getAmount()), currency, row.getDescription(), row.getTransactionDate(), row.getCreatedAt());
	}
}
