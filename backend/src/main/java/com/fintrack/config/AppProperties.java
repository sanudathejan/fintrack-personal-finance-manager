package com.fintrack.config;

import java.net.URI;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("fintrack")
public record AppProperties(
		@NotNull EnvironmentName environment,
		List<String> corsAllowedOrigins,
		@Positive long jwtExpirationMs) {

	public AppProperties {
		corsAllowedOrigins = corsAllowedOrigins == null ? List.of() : List.copyOf(corsAllowedOrigins);
	}

	public enum EnvironmentName {
		DEVELOPMENT, PRODUCTION, TEST
	}

	@AssertTrue(message = "CORS origins must be exact HTTP(S) origins without credentials, paths, queries, or fragments")
	public boolean isCorsOriginsValid() {
		return corsAllowedOrigins.stream().allMatch(AppProperties::isHttpOrigin);
	}

	private static boolean isHttpOrigin(String value) {
		try {
			URI origin = URI.create(value);
			return ("http".equals(origin.getScheme()) || "https".equals(origin.getScheme()))
					&& origin.getHost() != null && origin.getRawUserInfo() == null
					&& origin.getRawPath().isEmpty() && origin.getRawQuery() == null
					&& origin.getRawFragment() == null && origin.getPort() != 0 && origin.getPort() <= 65535
					&& !origin.getRawAuthority().endsWith(":");
		} catch (IllegalArgumentException invalidUri) {
			return false;
		}
	}
}
