package com.fintrack.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("local & !prod")
class OpenApiConfig {

	@Bean
	OpenAPI finTrackOpenApi() {
		return new OpenAPI().info(new Info()
				.title("FinTrack REST API")
				.version("1.0.0")
				.description("REST API for the FinTrack Personal Finance Management Platform.")
				.contact(new Contact().name("Sanuda Thejan")));
	}
}
