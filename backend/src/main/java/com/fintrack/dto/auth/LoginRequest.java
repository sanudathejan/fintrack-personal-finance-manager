package com.fintrack.dto.auth;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

public record LoginRequest(
		@JsonDeserialize(using = RegisterRequest.StringValue.class) @NotBlank @Email @Size(max = 254) String email,
		@JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
		@JsonDeserialize(using = RegisterRequest.StringValue.class) @NotNull @RegistrationPassword String password) {

	public LoginRequest {
		email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
	}

	@Override
	public String toString() {
		return "LoginRequest[redacted]";
	}
}
