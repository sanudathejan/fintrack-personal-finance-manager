package com.fintrack.service;

import java.util.Locale;
import java.util.UUID;

import com.fintrack.api.ApiFailure;
import com.fintrack.dto.auth.LoginRequest;
import com.fintrack.dto.auth.LoginResponse;
import com.fintrack.dto.auth.ProfileUpdate;
import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.dto.auth.RegisterResponse;
import com.fintrack.entity.User;
import com.fintrack.repository.UserRepository;
import com.fintrack.security.JwtTokens;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
	private final UserRepository users;
	private final PasswordEncoder encoder;
	private final JwtTokens tokens;
	private final DefaultCategories defaultCategories;
	private final String dummyHash;

	public AuthService(UserRepository users, PasswordEncoder encoder, JwtTokens tokens, DefaultCategories defaultCategories) {
		this.users = users;
		this.encoder = encoder;
		this.tokens = tokens;
		this.defaultCategories = defaultCategories;
		this.dummyHash = encoder.encode(UUID.randomUUID().toString());
	}

	@Transactional
	public RegisterResponse register(RegisterRequest request) {
		String hashed = encoder.encode(request.password());
		if (users.existsByEmail(request.email())) {
			throw duplicateEmail();
		}
		try {
			var user = users.saveAndFlush(new User(request.fullName(), request.email(), hashed));
			defaultCategories.createForNewUser(user);
			return RegisterResponse.fromPersistedUser(user);
		} catch (DataIntegrityViolationException error) {
			if (error.getMostSpecificCause() instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState())
					&& error.getCause() instanceof ConstraintViolationException constraint
					&& constraint.getConstraintName() != null
					&& constraint.getConstraintName().toLowerCase(Locale.ROOT).contains("uq_users_email")) {
				throw duplicateEmail();
			}
			throw error;
		}
	}

	public LoginResponse login(LoginRequest request) {
		var user = users.findByEmail(request.email());
		var storedHash = user.map(User::getPasswordHash).filter(hash -> hash.startsWith("$argon2id$"));
		boolean matches = encoder.matches(request.password(), storedHash.orElse(dummyHash));
		if (!matches || storedHash.isEmpty()) {
			throw new ApiFailure(HttpStatus.UNAUTHORIZED, "Invalid email or password");
		}
		return new LoginResponse(tokens.issue(user.orElseThrow().getId()), "Bearer", tokens.expiresInSeconds());
	}

	@Transactional(readOnly = true)
	public RegisterResponse profile(UUID userId) {
		return RegisterResponse.fromPersistedUser(requireUser(userId));
	}

	@Transactional
	public RegisterResponse updateProfile(UUID userId, ProfileUpdate update) {
		var user = requireUser(userId);
		user.updateProfile(update.fullName(), update.theme());
		return RegisterResponse.fromPersistedUser(user);
	}

	private User requireUser(UUID id) {
		return users.findById(id).orElseThrow(() -> ApiFailure.missing("User"));
	}

	private ApiFailure duplicateEmail() {
		return ApiFailure.conflict("An account with that email already exists");
	}
}
