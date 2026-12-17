package com.fintrack.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class PlanningDtos {
	private PlanningDtos() {
	}

	public record BudgetInput(@NotNull UUID categoryId, @NotNull YearMonth month,
			@NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount) {
	}

	public enum BudgetStatus { ON_TRACK, NEAR_LIMIT, LIMIT_REACHED, OVER_BUDGET }

	public record BudgetView(UUID id, UUID categoryId, YearMonth month, String amount, String usedAmount,
			String remainingAmount, String utilizationPercent, String currency, BudgetStatus status) {
	}

	public record GoalInput(@NotBlank @Size(max = 120) String name,
			@NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal targetAmount, LocalDate deadline) {
		public GoalInput {
			name = name == null ? null : name.strip();
		}
	}

	public enum GoalStatus { IN_PROGRESS, COMPLETED, OVERDUE }

	public record GoalView(UUID id, String name, String targetAmount, LocalDate deadline, Instant createdAt,
			String savedAmount, String remainingAmount, String progressPercent, String currency, GoalStatus status) {
	}

	public record ContributionInput(
			@NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
			@NotNull LocalDate contributionDate) {
	}

	public record ContributionView(UUID id, UUID goalId, String amount, String currency, LocalDate contributionDate) {
	}
}
