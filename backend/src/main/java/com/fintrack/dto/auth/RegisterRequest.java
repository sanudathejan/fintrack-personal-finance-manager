package com.fintrack.dto.auth;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RegisterRequest(
		@JsonDeserialize(using = RegisterRequest.StringValue.class)
		@NotBlank(message = "Full name is required")
		@Size(max = 100, message = "Full name must be at most 100 characters")
		String fullName,

		@JsonDeserialize(using = RegisterRequest.StringValue.class)
		@NotBlank(message = "Email is required")
		@Email(message = "Email must be a valid email address")
		@Size(max = 254, message = "Email must be at most 254 characters")
		String email,

		@JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
		@JsonDeserialize(using = RegisterRequest.StringValue.class)
		@NotNull(message = "Password is required")
		@RegistrationPassword
		String password) {

	public RegisterRequest {
		fullName = fullName == null ? null : fullName.strip();
		email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
	}

	@Override
	public String toString() {
		return "RegisterRequest[redacted]";
	}

	/** Prevent scalar coercion for this DTO without changing the application mapper. */
	public static final class StringValue extends ValueDeserializer<String> {

		@Override
		public String deserialize(JsonParser parser, DeserializationContext context) {
			if (parser.currentToken() != JsonToken.VALUE_STRING) {
				return context.reportInputMismatch(String.class, "Registration fields must be JSON strings");
			}
			return parser.getString();
		}
	}
}
