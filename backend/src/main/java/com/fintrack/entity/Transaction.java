package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fintrack.enums.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SourceType;

@Entity
@Table(name = "transactions")
public class Transaction {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_transactions_user"))
	private User user;

	// Flyway owns the composite account and category foreign keys.
	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "account_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
	private Account account;

	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "category_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
	private Category category;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private TransactionType type;

	@NotNull
	@Positive
	@Digits(integer = 17, fraction = 2)
	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal amount;

	@Size(max = 500)
	@Column(length = 500)
	private String description;

	@NotNull
	@Column(name = "transaction_date", nullable = false)
	private LocalDate transactionDate;

	@CreationTimestamp(source = SourceType.DB)
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Transaction() {
	}

	public Transaction(User user, Account account, Category category, TransactionType type,
			BigDecimal amount, String description, LocalDate transactionDate) {
		this.user = user;
		update(account, category, type, amount, description, transactionDate);
	}

	public void update(Account account, Category category, TransactionType type, BigDecimal amount,
			String description, LocalDate transactionDate) {
		this.account = account;
		this.category = category;
		this.type = type;
		this.amount = amount;
		String normalizedDescription = description == null ? "" : description.strip();
		this.description = normalizedDescription.isEmpty() ? null : normalizedDescription;
		this.transactionDate = transactionDate;
	}

	public UUID getId() {
		return id;
	}

	@JsonIgnore
	public User getUser() {
		return user;
	}

	@JsonIgnore
	public Account getAccount() {
		return account;
	}

	@JsonIgnore
	public Category getCategory() {
		return category;
	}

	public TransactionType getType() {
		return type;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public String getDescription() {
		return description;
	}

	public LocalDate getTransactionDate() {
		return transactionDate;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
