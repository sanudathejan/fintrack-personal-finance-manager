package com.fintrack.config;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class AppPropertiesTests {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withUserConfiguration(PropertiesConfiguration.class)
			.withPropertyValues("fintrack.environment=production", "fintrack.jwt-expiration-ms=120000");

	@Test
	void bindsTypedSettingsAndCommaSeparatedOrigins() {
		runner.withPropertyValues("fintrack.cors-allowed-origins=https://app.example, https://admin.example:8443")
				.run(context -> {
					var properties = context.getBean(AppProperties.class);
					assertThat(properties.environment()).isEqualTo(AppProperties.EnvironmentName.PRODUCTION);
					assertThat(properties.jwtExpirationMs()).isEqualTo(120000);
					assertThat(properties.corsAllowedOrigins()).containsExactly("https://app.example", "https://admin.example:8443");
				});
	}

	@ParameterizedTest
	@ValueSource(strings = {"*", "https://*.example", "https://app.example/path", "https://app.example?query"})
	void rejectsInvalidOrigins(String origin) {
		runner.withPropertyValues("fintrack.cors-allowed-origins=" + origin).run(context ->
				assertThat(context.getStartupFailure()).hasStackTraceContaining("CORS origins must be exact HTTP(S) origins"));
	}

	@Test
	void rejectsNonPositiveJwtExpiration() {
		runner.withPropertyValues("fintrack.jwt-expiration-ms=0").run(context ->
				assertThat(context.getStartupFailure()).hasStackTraceContaining("jwtExpirationMs"));
	}

	@Test
	void productionRejectsMissingOrInsecureOrigins() {
		var environment = new MockEnvironment();
		environment.setActiveProfiles("prod");
		var security = new SecurityConfig();
		for (List<String> origins : List.of(List.<String>of(), List.of("http://app.example"))) {
			var properties = new AppProperties(AppProperties.EnvironmentName.PRODUCTION, origins, 120000);
			assertThatIllegalStateException().isThrownBy(() -> security.corsConfigurationSource(properties, environment))
					.withMessageContaining("explicit HTTPS origins");
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(AppProperties.class)
	static class PropertiesConfiguration {
	}
}
