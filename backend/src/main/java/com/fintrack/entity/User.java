package com.fintrack.entity;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fintrack.enums.Theme;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SourceType;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uq_users_email", columnNames = "email"))
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@NotBlank
	@Size(max = 100)
	@Column(name = "full_name", nullable = false, length = 100)
	private String fullName;

	@NotBlank
	@Email
	@Size(max = 254)
	@Column(nullable = false, length = 254)
	private String email;

	@JsonIgnore
	@NotBlank
	@Size(max = 255)
	@Column(name = "password_hash", nullable = false, length = 255)
	private String passwordHash;

	@NotNull
	@Pattern(regexp = "[A-Z]{3}")
	@Column(nullable = false, length = 3)
	private String currency = "LKR";

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Theme theme = Theme.SYSTEM;

	@CreationTimestamp(source = SourceType.DB)
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected User() {
	}

	/** Creates a user from an already encoded password hash. */
	public User(String fullName, String email, String encodedPasswordHash) {
		this.fullName = fullName == null ? null : fullName.strip();
		this.email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
		this.passwordHash = encodedPasswordHash;
	}

	public User(String fullName, String email, String encodedPasswordHash, String currency, Theme theme) {
		this(fullName, email, encodedPasswordHash);
		this.currency = currency;
		this.theme = theme;
	}

	public UUID getId() {
		return id;
	}

	public String getFullName() {
		return fullName;
	}

	public String getEmail() {
		return email;
	}

	@JsonIgnore
	public String getPasswordHash() {
		return passwordHash;
	}

	public String getCurrency() {
		return currency;
	}

	public Theme getTheme() {
		return theme;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void updateProfile(String fullName, Theme theme) {
		if (fullName != null) {
			this.fullName = fullName.strip();
		}
		if (theme != null) {
			this.theme = theme;
		}
	}
}
