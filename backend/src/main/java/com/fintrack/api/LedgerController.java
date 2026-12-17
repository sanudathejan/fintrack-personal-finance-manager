package com.fintrack.api;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.fintrack.dto.LedgerDtos.*;
import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import com.fintrack.service.LedgerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class LedgerController {
	private final LedgerService ledger;

	LedgerController(LedgerService ledger) {
		this.ledger = ledger;
	}

	@GetMapping("/accounts")
	List<AccountView> accounts(@AuthenticationPrincipal UUID owner, @RequestParam(required = false) AccountType type) {
		return ledger.accounts(owner, type);
	}

	@PostMapping("/accounts")
	ResponseEntity<AccountView> createAccount(@AuthenticationPrincipal UUID owner, @Valid @RequestBody AccountInput input) {
		var result = ledger.createAccount(owner, input);
		return ResponseEntity.created(URI.create("/api/v1/accounts/" + result.id())).body(result);
	}

	@GetMapping("/accounts/{id}")
	AccountView account(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		return ledger.accountById(owner, id);
	}

	@PutMapping("/accounts/{id}")
	AccountView updateAccount(@AuthenticationPrincipal UUID owner, @PathVariable UUID id,
			@Valid @RequestBody AccountInput input) {
		return ledger.updateAccount(owner, id, input);
	}

	@DeleteMapping("/accounts/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteAccount(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		ledger.deleteAccount(owner, id);
	}

	@GetMapping("/categories")
	List<CategoryView> categories(@AuthenticationPrincipal UUID owner,
			@RequestParam(required = false) TransactionType type) {
		return ledger.categories(owner, type);
	}

	@PostMapping("/categories")
	ResponseEntity<CategoryView> createCategory(@AuthenticationPrincipal UUID owner,
			@Valid @RequestBody CategoryInput input) {
		var result = ledger.createCategory(owner, input);
		return ResponseEntity.created(URI.create("/api/v1/categories/" + result.id())).body(result);
	}

	@GetMapping("/categories/{id}")
	CategoryView category(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		return ledger.categoryById(owner, id);
	}

	@PutMapping("/categories/{id}")
	CategoryView updateCategory(@AuthenticationPrincipal UUID owner, @PathVariable UUID id,
			@Valid @RequestBody CategoryInput input) {
		return ledger.updateCategory(owner, id, input);
	}

	@DeleteMapping("/categories/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteCategory(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		ledger.deleteCategory(owner, id);
	}

	@GetMapping("/transactions")
	PageView<TransactionView> transactions(@AuthenticationPrincipal UUID owner,
			@RequestParam(required = false) UUID accountId, @RequestParam(required = false) UUID categoryId,
			@RequestParam(required = false) TransactionType type, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to, @RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "transactionDate,desc") String sort) {
		return ledger.history(owner, accountId, categoryId, type, from, to, q, page, size, sort);
	}

	@PostMapping("/transactions")
	ResponseEntity<TransactionView> createTransaction(@AuthenticationPrincipal UUID owner,
			@Valid @RequestBody TransactionInput input) {
		var result = ledger.createTransaction(owner, input);
		return ResponseEntity.created(URI.create("/api/v1/transactions/" + result.id())).body(result);
	}

	@GetMapping("/transactions/{id}")
	TransactionView transaction(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		return ledger.transactionById(owner, id);
	}

	@PutMapping("/transactions/{id}")
	TransactionView updateTransaction(@AuthenticationPrincipal UUID owner, @PathVariable UUID id,
			@Valid @RequestBody TransactionInput input) {
		return ledger.updateTransaction(owner, id, input);
	}

	@DeleteMapping("/transactions/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteTransaction(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		ledger.deleteTransaction(owner, id);
	}
}
