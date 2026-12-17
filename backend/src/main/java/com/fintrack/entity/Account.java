package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fintrack.enums.AccountType;
import jakarta.persistence.Column;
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
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SourceType;

@Entity
@Table(name = "accounts", uniqueConstraints = @UniqueConstraint(
		name = "uq_accounts_user_id_id", columnNames = {"user_id", "id"}))
public class Account {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_accounts_user"))
	private User user;

	@NotBlank
	@Size(max = 100)
	@Column(nullable = false, length = 100)
	private String name;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private AccountType type;

	@NotNull
	@Digits(integer = 17, fraction = 2)
	@Column(name = "opening_balance", nullable = false, precision = 19, scale = 2)
	private BigDecimal openingBalance = BigDecimal.ZERO.setScale(2);

	@CreationTimestamp(source = SourceType.DB)
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Account() {
	}

	public Account(User user, String name, AccountType type) {
		this.user = user;
		this.name = name == null ? null : name.strip();
		this.type = type;
	}

	public Account(User user, String name, AccountType type, BigDecimal openingBalance) {
		this(user, name, type);
		this.openingBalance = openingBalance;
	}

	public void update(String name, AccountType type, BigDecimal openingBalance) {
		this.name = name.strip();
		this.type = type;
		this.openingBalance = openingBalance;
	}

	public UUID getId() {
		return id;
	}

	@JsonIgnore
	public User getUser() {
		return user;
	}

	public String getName() {
		return name;
	}

	public AccountType getType() {
		return type;
	}

	public BigDecimal getOpeningBalance() {
		return openingBalance;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
