package com.fintrack.config;

import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.fintrack.security.JwtTokens;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
class CredentialsConfig {
	@Bean
	PasswordEncoder passwordEncoder() {
		return new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2);
	}

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	JwtTokens jwtTokens(AppProperties properties, Clock clock, Environment environment,
			@Value("${JWT_SECRET:}") String encodedSecret, @Value("${fintrack.jwt-issuer}") String issuer) {
		if (issuer.isBlank() || properties.jwtExpirationMs() < 1_000 || properties.jwtExpirationMs() > 3_600_000) {
			throw new IllegalStateException("JWT requires an issuer and an expiration between one second and one hour");
		}
		boolean isolatedTest = environment.matchesProfiles("test")
				&& environment.getProperty("spring.datasource.url", "").startsWith("jdbc:h2:mem:");
		SecretKey key = isolatedTest ? Jwts.SIG.HS256.key().build() : decodeKey(encodedSecret);
		return new JwtTokens(key, issuer, Duration.ofMillis(properties.jwtExpirationMs()), clock);
	}

	private SecretKey decodeKey(String encodedSecret) {
		byte[] bytes;
		try {
			bytes = Base64.getDecoder().decode(encodedSecret);
		} catch (IllegalArgumentException invalidSecret) {
			throw new IllegalStateException("JWT_SECRET must contain a Base64-encoded 256-bit signing key");
		}
		if (bytes.length != 32) {
			throw new IllegalStateException("JWT_SECRET must contain a Base64-encoded 256-bit signing key");
		}
		return new SecretKeySpec(bytes, "HmacSHA256");
	}
}
