package com.fintrack.config;

import java.util.List;

import jakarta.servlet.DispatcherType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AppProperties.class)
class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment,
			UrlBasedCorsConfigurationSource corsConfigurationSource) throws Exception {
		boolean local = environment.matchesProfiles("local & !prod");

		return http
				.cors(cors -> cors.configurationSource(corsConfigurationSource))
				.csrf(withDefaults())
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
				.authorizeHttpRequests(requests -> {
					requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
					requests.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
					if (local) {
						requests.requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
								"/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll();
					}
					requests.anyRequest().authenticated();
				})
				.build();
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
		cors.setAllowCredentials(false);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/v1/**", cors);
		return source;
	}
}
