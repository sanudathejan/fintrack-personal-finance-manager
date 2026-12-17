package com.fintrack;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.fintrack.repository.UserRepository;
import com.fintrack.security.JwtTokens;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthenticationTests {
	private static final String PASSWORD = " synthetic password 🌿 ";

	@LocalServerPort
	private int port;
	@Autowired
	private JsonMapper json;
	@Autowired
	private UserRepository users;
	@Autowired
	private PasswordEncoder encoder;

	@Test
	void exercisesRegistrationLoginProfileAndHeaderOnlyLogout() throws Exception {
		String email = UUID.randomUUID() + "@example.test";
		String credentials = json.createObjectNode().put("email", " " + email.toUpperCase(java.util.Locale.ROOT))
				.put("password", PASSWORD).put("fullName", " Synthetic User ").put("isAdmin", true).toString();
		assertThat(send("GET", "/users/me", null, null).statusCode()).isEqualTo(401);
		assertThat(send("PATCH", "/users/me", null, "{}").statusCode()).isEqualTo(401);
		var registered = send("POST", "/auth/register", null, credentials);
		assertThat(registered.statusCode()).isEqualTo(201);
		var profile = json.readTree(registered.body());
		assertThat(profile.get("email").asString()).isEqualTo(email);
		assertThat(profile.get("currency").asString()).isEqualTo("LKR");
		assertThat(profile.has("passwordHash")).isFalse();
		assertThat(profile.has("isAdmin")).isFalse();
		assertThat(encoder.matches(PASSWORD, users.findByEmail(email).orElseThrow().getPasswordHash())).isTrue();
		assertThat(send("POST", "/auth/register", null, credentials).statusCode()).isEqualTo(409);
		assertThat(send("POST", "/auth/register", null, "{}").statusCode()).isEqualTo(400);

		var login = send("POST", "/auth/login", null, credentials);
		assertThat(login.statusCode()).isEqualTo(200);
		assertThat(login.headers().firstValue("Cache-Control")).contains("no-store");
		String token = json.readTree(login.body()).get("accessToken").asString();
		assertThat(send("GET", "/users/me", "invalid", null).statusCode()).isEqualTo(401);
		assertThat(send("GET", "/users/me", token, null).statusCode()).isEqualTo(200);
		var changed = send("PATCH", "/users/me", token, """
				{"fullName":" Updated Name ","theme":"DARK","currency":"USD","id":"synthetic"}
				""");
		assertThat(changed.statusCode()).isEqualTo(200);
		var updated = json.readTree(changed.body());
		assertThat(updated.get("id")).isEqualTo(profile.get("id"));
		assertThat(updated.get("currency").asString()).isEqualTo("LKR");
		assertThat(updated.get("theme").asString()).isEqualTo("DARK");
		assertThat(send("POST", "/auth/logout", token, null).statusCode()).isEqualTo(204);
		assertThat(send("GET", "/users/me", token, null).statusCode()).isEqualTo(200);

		String incorrect = json.createObjectNode().put("email", email)
				.put("password", "synthetic wrong password").toString();
		String missing = json.createObjectNode().put("email", "missing@example.test").put("password", PASSWORD).toString();
		var wrong = send("POST", "/auth/login", null, incorrect);
		var unknown = send("POST", "/auth/login", null, missing);
		assertThat(wrong.statusCode()).isEqualTo(401);
		assertThat(unknown.statusCode()).isEqualTo(401);
		assertThat(json.readTree(wrong.body()).get("detail")).isEqualTo(json.readTree(unknown.body()).get("detail"));
	}

	@Test
	void argon2UsesUniqueSaltsAndDoesNotTruncateLongUnicodePasswords() {
		String longPassword = "🌿".repeat(127) + "a";
		String hash = encoder.encode(longPassword);
		assertThat(hash.startsWith("$argon2id$v=19$m=19456,t=2,p=1$") && hash.length() <= 255).isTrue();
		assertThat(hash.equals(encoder.encode(longPassword))).isFalse();
		assertThat(encoder.matches(longPassword, hash)).isTrue();
		assertThat(encoder.matches("🌿".repeat(127) + "b", hash)).isFalse();
	}

	@Test
	void rejectsInvalidSignatureIssuerExpirationAndFormat() {
		var key = Jwts.SIG.HS256.key().build();
		var now = Instant.parse("2026-01-01T00:00:00Z");
		var clock = Clock.fixed(now, ZoneOffset.UTC);
		var issuer = new JwtTokens(key, "fintrack", Duration.ofMinutes(15), clock);
		var user = UUID.randomUUID();
		String token = issuer.issue(user);
		assertThat(issuer.subject(token)).isEqualTo(user);
		var otherKey = new JwtTokens(Jwts.SIG.HS256.key().build(), "fintrack", Duration.ofMinutes(15), clock);
		var otherIssuer = new JwtTokens(key, "other", Duration.ofMinutes(15), clock);
		var later = new JwtTokens(key, "fintrack", Duration.ofMinutes(15),
				Clock.fixed(now.plusSeconds(901), ZoneOffset.UTC));
		assertThatThrownBy(() -> otherKey.subject(token)).isInstanceOf(JwtException.class);
		assertThatThrownBy(() -> otherIssuer.subject(token)).isInstanceOf(JwtException.class);
		assertThatThrownBy(() -> later.subject(token)).isInstanceOf(JwtException.class);
		assertThatThrownBy(() -> issuer.subject("malformed")).isInstanceOf(JwtException.class);
	}

	private HttpResponse<String> send(String verb, String path, String token, String body) throws Exception {
		var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1" + path))
				.timeout(Duration.ofSeconds(10));
		if (token != null) {
			builder.header("Authorization", "Bearer " + token);
		}
		if (body != null) {
			builder.header("Content-Type", "application/json");
		}
		return HttpClient.newHttpClient().send(builder.method(verb, body == null ? HttpRequest.BodyPublishers.noBody()
				: HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
	}
}
