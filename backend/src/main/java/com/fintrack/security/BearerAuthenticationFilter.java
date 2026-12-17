package com.fintrack.security;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import com.fintrack.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

public final class BearerAuthenticationFilter extends OncePerRequestFilter {
	private final JwtTokens tokens;
	private final UserRepository users;
	private final AuthenticationEntryPoint unauthorized;

	public BearerAuthenticationFilter(JwtTokens tokens, UserRepository users, AuthenticationEntryPoint unauthorized) {
		this.tokens = tokens;
		this.users = users;
		this.unauthorized = unauthorized;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
			UUID userId;
			try {
				if (authorization.length() > 2048) {
					throw new IllegalArgumentException("Token exceeds maximum length");
				}
				userId = tokens.subject(authorization.substring(7));
			} catch (JwtException | IllegalArgumentException invalidToken) {
				unauthorized.commence(request, response, new BadCredentialsException("Invalid bearer token"));
				return;
			}
			if (!users.existsById(userId)) {
				unauthorized.commence(request, response, new BadCredentialsException("Invalid bearer token"));
				return;
			}
			var context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
			SecurityContextHolder.setContext(context);
		}
		chain.doFilter(request, response);
	}
}
