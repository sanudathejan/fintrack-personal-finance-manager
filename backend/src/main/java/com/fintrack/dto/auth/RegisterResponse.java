package com.fintrack.dto.auth;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fintrack.entity.User;
import com.fintrack.enums.Theme;

public record RegisterResponse(UUID id, String fullName, String email, String currency, Theme theme,
		@JsonFormat(shape = JsonFormat.Shape.STRING) Instant createdAt) {

	/** Map a user after persistence has generated its ID and creation timestamp. */
	public static RegisterResponse fromPersistedUser(User user) {
		return new RegisterResponse(Objects.requireNonNull(user.getId(), "User ID is required"),
				user.getFullName(), user.getEmail(), user.getCurrency(), user.getTheme(),
				Objects.requireNonNull(user.getCreatedAt(), "User creation timestamp is required"));
	}
}
