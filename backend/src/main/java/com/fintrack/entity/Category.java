package com.fintrack.entity;

import java.util.Locale;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fintrack.enums.TransactionType;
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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "categories", uniqueConstraints = {
		@UniqueConstraint(name = "uq_categories_user_id_id", columnNames = {"user_id", "id"}),
		@UniqueConstraint(name = "uq_categories_user_id_id_type", columnNames = {"user_id", "id", "type"})
})
public class Category {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@JsonIgnore
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_categories_user"))
	private User user;

	@NotBlank
	@Size(max = 80)
	@Column(nullable = false, length = 80)
	private String name;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false, length = 10)
	private TransactionType type;

	@Pattern(regexp = "#[0-9A-F]{6}")
	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(length = 7)
	private String color;

	@Size(max = 60)
	@Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*")
	@Column(length = 60)
	private String icon;

	protected Category() {
	}

	public Category(User user, String name, TransactionType type) {
		this(user, name, type, null, null);
	}

	public Category(User user, String name, TransactionType type, String color, String icon) {
		this.user = user;
		this.type = type;
		updateMetadata(name, color, icon);
	}

	public void updateMetadata(String name, String color, String icon) {
		this.name = name == null ? null : name.strip();
		this.color = color == null ? null : color.toUpperCase(Locale.ROOT);
		this.icon = icon;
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

	public TransactionType getType() {
		return type;
	}

	public String getColor() {
		return color;
	}

	public String getIcon() {
		return icon;
	}
}
