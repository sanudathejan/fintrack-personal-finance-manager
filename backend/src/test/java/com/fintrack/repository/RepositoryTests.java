package com.fintrack.repository;

import java.util.Locale;
import java.util.UUID;

import com.fintrack.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RepositoryTests {

	@Autowired
	private ApplicationContext context;

	@Autowired
	private UserRepository users;

	@Test
	void discoversAllSevenRepositoriesWithTheH2Profile() {
		assertThat(context.getBeanNamesForType(JpaRepository.class)).containsExactlyInAnyOrder(
				"userRepository", "accountRepository", "categoryRepository", "transactionRepository",
				"budgetRepository", "savingsGoalRepository", "savingsContributionRepository");
	}

	@Test
	@Transactional
	void findsOnlyTheCanonicalEmailAndDetectsMissingUsers() {
		String raw = " \tRepo-" + UUID.randomUUID() + "@Example.TEST ";
		String canonical = raw.strip().toLowerCase(Locale.ROOT);
		var user = users.saveAndFlush(new User("Synthetic repository owner", raw, "synthetic-encoded-fixture"));

		assertThat(users.findByEmail(canonical)).get().extracting(User::getId).isEqualTo(user.getId());
		assertThat(users.findById(user.getId())).get().extracting(User::getEmail).isEqualTo(canonical);
		assertThat(users.existsByEmail(canonical)).isTrue();
		assertThat(users.findByEmail(raw.strip())).isEmpty();
		assertThat(users.findByEmail(UUID.randomUUID() + "@example.test")).isEmpty();
		assertThat(users.existsByEmail(UUID.randomUUID() + "@example.test")).isFalse();
		assertThat(users.findById(UUID.randomUUID())).isEmpty();
	}
}
