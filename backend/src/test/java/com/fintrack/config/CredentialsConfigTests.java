package com.fintrack.config;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class CredentialsConfigTests {
	@Test
	void refusesToGenerateAnImplicitSigningKeyForPostgres() {
		var environment = new MockEnvironment().withProperty("spring.datasource.url", "jdbc:postgresql://localhost/fintrack");
		environment.setActiveProfiles("test");
		var properties = new AppProperties(AppProperties.EnvironmentName.PRODUCTION, List.of(), 900000);
		assertThatIllegalStateException().isThrownBy(() ->
				new CredentialsConfig().jwtTokens(properties, Clock.systemUTC(), environment, "", "fintrack"))
				.withMessageContaining("JWT_SECRET");
	}
}
