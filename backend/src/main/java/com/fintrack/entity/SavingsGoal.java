package com.fintrack.entity;

import java.math.BigDecimal;
import java.time.Instant;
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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SourceType;

@Entity
@Table(name = "savings_goals")
public class SavingsGoal {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_savings_goals_user"))
	private User user;

	@NotBlank
	@Size(max = 120)
	@Column(nullable = false, length = 120)
	private String name;

	@NotNull
	@Positive
	@Digits(integer = 17, fraction = 2)
	@Column(name = "target_amount", nullable = false, precision = 19, scale = 2)
	private BigDecimal targetAmount;

	private LocalDate deadline;

	@CreationTimestamp(source = SourceType.DB)
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected SavingsGoal() {
	}

	public SavingsGoal(User user, String name, BigDecimal targetAmount, LocalDate deadline) {
		this.user = user;
		update(name, targetAmount, deadline);
	}

	public void update(String name, BigDecimal targetAmount, LocalDate deadline) {
		this.name = name == null ? null : name.strip();
		this.targetAmount = targetAmount;
		this.deadline = deadline;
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

	public BigDecimal getTargetAmount() {
		return targetAmount;
	}

	public LocalDate getDeadline() {
		return deadline;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
