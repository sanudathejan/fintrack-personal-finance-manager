package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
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
@Table(name = "budgets")
public class Budget {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	// Flyway enforces both joins through a single composite foreign key to categories.
	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
	private User user;

	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "category_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
	private Category category;

	@NotNull
	@Positive
	@Digits(integer = 17, fraction = 2)
	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal amount;

	@NotNull
	@Column(nullable = false)
	private LocalDate month;

	protected Budget() {
	}

	public Budget(User user, Category category, BigDecimal amount, LocalDate month) {
		this.user = user;
		update(category, amount, month);
	}

	public void update(Category category, BigDecimal amount, LocalDate month) {
		this.category = category;
		this.amount = amount;
		this.month = month == null ? null : month.withDayOfMonth(1);
	}

	public UUID getId() {
		return id;
	}

	@JsonIgnore
	public User getUser() {
		return user;
	}

	@JsonIgnore
	public Category getCategory() {
		return category;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public LocalDate getMonth() {
		return month;
	}
}
