package com.fintrack.dto.auth;

import com.fintrack.enums.Theme;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

public record ProfileUpdate(
		@JsonDeserialize(using = RegisterRequest.StringValue.class)
		@Size(max = 100) @Pattern(regexp = "(?s).*\\P{IsWhite_Space}.*") String fullName, Theme theme) {
	public ProfileUpdate {
		fullName = fullName == null ? null : fullName.strip();
	}
}
