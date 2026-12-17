package com.fintrack.config;

import java.io.IOException;
import java.util.List;

import com.fintrack.repository.UserRepository;
import com.fintrack.security.BearerAuthenticationFilter;
import com.fintrack.security.JwtTokens;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AppProperties.class)
class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment,
			UrlBasedCorsConfigurationSource corsConfigurationSource, JwtTokens tokens,
			UserRepository users, JsonMapper json) throws Exception {
		boolean local = environment.matchesProfiles("local & !prod");
		AuthenticationEntryPoint unauthorized = (request, response, error) -> {
			response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
			writeProblem(json, response, HttpStatus.UNAUTHORIZED, "Authentication is required");
		};

		return http
				.cors(cors -> cors.configurationSource(corsConfigurationSource))
				.csrf(csrf -> csrf.ignoringRequestMatchers("/api/v1/**"))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.requestCache(cache -> cache.disable())
				.logout(logout -> logout.disable())
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(unauthorized)
						.accessDeniedHandler((request, response, error) ->
								writeProblem(json, response, HttpStatus.FORBIDDEN, "Access is forbidden")))
				.addFilterBefore(new BearerAuthenticationFilter(tokens, users, unauthorized),
						AnonymousAuthenticationFilter.class)
				.authorizeHttpRequests(requests -> {
					requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
					requests.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
					requests.requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll();
					if (local) {
						requests.requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
								"/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll();
					}
					requests.anyRequest().authenticated();
				})
				.build();
	}

	private void writeProblem(JsonMapper json, HttpServletResponse response, HttpStatus status, String detail)
			throws IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		json.writeValue(response.getOutputStream(), ProblemDetail.forStatusAndDetail(status, detail));
	}

	@Bean
	UrlBasedCorsConfigurationSource corsConfigurationSource(AppProperties properties, Environment environment) {
		List<String> origins = properties.corsAllowedOrigins();
		if (environment.matchesProfiles("prod")
				&& (origins.isEmpty() || origins.stream().anyMatch(origin -> !origin.startsWith("https://")))) {
			throw new IllegalStateException("CORS_ALLOWED_ORIGINS must list explicit HTTPS origins in the prod profile");
		}

		CorsConfiguration cors = new CorsConfiguration();
		cors.setAllowedOrigins(origins);
		cors.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE"));
		cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
		cors.setExposedHeaders(List.of(HttpHeaders.CONTENT_DISPOSITION, HttpHeaders.LOCATION));
		cors.setAllowCredentials(false);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/v1/**", cors);
		return source;
	}
}
