package com.fintrack.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.fintrack.enums.AccountType;
import com.fintrack.enums.TransactionType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

public final class LedgerDtos {
	private LedgerDtos() {
	}

	public record AccountInput(@NotBlank @Size(max = 100) String name, @NotNull AccountType type,
			@Digits(integer = 17, fraction = 2) BigDecimal openingBalance) {
		public AccountInput {
			name = name == null ? null : name.strip();
		}
	}

	public record AccountView(UUID id, String name, AccountType type, String openingBalance, String balance,
			String currency, Instant createdAt) {
	}

	public record CategoryInput(@NotBlank @Size(max = 80) String name, @NotNull TransactionType type,
			@Pattern(regexp = "#[0-9A-Fa-f]{6}") String color,
			@Size(max = 60) @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") String icon) {
		public CategoryInput {
			name = name == null ? null : name.strip();
		}
	}

	public record CategoryView(UUID id, String name, TransactionType type, String color, String icon) {
	}

	public record TransactionInput(@NotNull UUID accountId, @NotNull UUID categoryId, @NotNull TransactionType type,
			@NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
			@Size(max = 500) String description, @NotNull LocalDate transactionDate) {
	}

	public record TransactionView(UUID id, UUID accountId, UUID categoryId, TransactionType type, String amount,
			String currency, String description, LocalDate transactionDate, Instant createdAt) {
	}

	public record PageView<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
		public static <T> PageView<T> of(Page<T> page) {
			return new PageView<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
					page.getTotalPages());
		}
	}
}
