package com.fintrack.dto.auth;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
	@Override
	public String toString() {
		return "LoginResponse[redacted]";
	}
}
