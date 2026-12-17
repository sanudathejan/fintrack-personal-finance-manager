package com.fintrack.security;

import java.time.Clock;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;

public final class JwtTokens {
	private final SecretKey key;
	private final String issuer;
	private final Duration lifetime;
	private final Clock clock;
	private final JwtParser parser;

	public JwtTokens(SecretKey key, String issuer, Duration lifetime, Clock clock) {
		this.key = key;
		this.issuer = issuer;
		this.lifetime = lifetime;
		this.clock = clock;
		this.parser = Jwts.parser().verifyWith(key).requireIssuer(issuer)
				.sig().clear().add(Jwts.SIG.HS256).and()
				.clock(() -> Date.from(clock.instant())).build();
	}

	public String issue(UUID userId) {
		var now = clock.instant();
		return Jwts.builder().issuer(issuer).subject(userId.toString()).id(UUID.randomUUID().toString())
				.issuedAt(Date.from(now)).expiration(Date.from(now.plus(lifetime)))
				.signWith(key, Jwts.SIG.HS256).compact();
	}

	public UUID subject(String token) {
		var claims = parser.parseSignedClaims(token).getPayload();
		if (claims.getExpiration() == null || claims.getIssuedAt() == null || claims.getSubject() == null) {
			throw new JwtException("Required token claims are missing");
		}
		return UUID.fromString(claims.getSubject());
	}

	public long expiresInSeconds() {
		return lifetime.toSeconds();
	}
}
