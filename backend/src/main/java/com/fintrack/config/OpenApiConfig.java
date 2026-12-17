package com.fintrack.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("local & !prod")
class OpenApiConfig {

	@Bean
	OpenAPI finTrackOpenApi() {
		return new OpenAPI().components(new Components().addSecuritySchemes("bearerAuth",
				new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))).info(new Info()
				.title("FinTrack REST API")
				.version("1.0.0")
				.description("REST API for the FinTrack Personal Finance Management Platform.")
				.contact(new Contact().name("Sanuda Thejan")));
	}

	@Bean
	OpenApiCustomizer bearerOperations() {
		return api -> api.getPaths().forEach((path, operations) -> {
			if (path.startsWith("/api/v1/") && !path.equals("/api/v1/auth/register")
					&& !path.equals("/api/v1/auth/login")) {
				operations.readOperations().forEach(operation ->
						operation.addSecurityItem(new SecurityRequirement().addList("bearerAuth")));
			}
		});
	}
}
