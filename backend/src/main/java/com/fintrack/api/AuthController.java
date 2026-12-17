package com.fintrack.api;

import java.util.UUID;

import com.fintrack.dto.auth.LoginRequest;
import com.fintrack.dto.auth.LoginResponse;
import com.fintrack.dto.auth.ProfileUpdate;
import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.dto.auth.RegisterResponse;
import com.fintrack.security.AuthThrottle;
import com.fintrack.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class AuthController {
	private final AuthService service;
	private final AuthThrottle throttle;

	AuthController(AuthService service, AuthThrottle throttle) {
		this.service = service;
		this.throttle = throttle;
	}

	@PostMapping("/auth/register")
	@ResponseStatus(HttpStatus.CREATED)
	RegisterResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
		return throttle.execute(http.getRemoteAddr(), () -> service.register(request));
	}

	@PostMapping("/auth/login")
	ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(throttle.execute(http.getRemoteAddr(), () -> service.login(request)));
	}

	@PostMapping("/auth/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout() {
		// The client discards its in-memory token.
	}

	@GetMapping("/users/me")
	RegisterResponse profile(@AuthenticationPrincipal UUID userId) {
		return service.profile(userId);
	}

	@PatchMapping("/users/me")
	RegisterResponse updateProfile(@AuthenticationPrincipal UUID userId, @Valid @RequestBody ProfileUpdate update) {
		return service.updateProfile(userId, update);
	}
}
