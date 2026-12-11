package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Entity
@Table(name = "savings_contributions")
public class SavingsContribution {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "goal_id", nullable = false, foreignKey = @ForeignKey(name = "fk_savings_contributions_goal"))
	private SavingsGoal goal;

	@NotNull
	@Positive
	@Digits(integer = 17, fraction = 2)
	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal amount;

	@NotNull
	@Column(name = "contribution_date", nullable = false)
	private LocalDate contributionDate;

	protected SavingsContribution() {
	}

	public SavingsContribution(SavingsGoal goal, BigDecimal amount, LocalDate contributionDate) {
		this.goal = goal;
		this.amount = amount;
		this.contributionDate = contributionDate;
	}

	public UUID getId() {
		return id;
	}

	@JsonIgnore
	public SavingsGoal getGoal() {
		return goal;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public LocalDate getContributionDate() {
		return contributionDate;
	}
}
