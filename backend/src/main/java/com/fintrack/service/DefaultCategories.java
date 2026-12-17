package com.fintrack.service;

import java.util.Map;

import com.fintrack.entity.Category;
import com.fintrack.entity.User;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.CategoryRepository;
import org.springframework.stereotype.Component;

@Component
class DefaultCategories {
	private final CategoryRepository categories;

	DefaultCategories(CategoryRepository categories) {
		this.categories = categories;
	}

	void createForNewUser(User user) {
		create(user, TransactionType.EXPENSE, Map.of("Food", "utensils", "Transport", "bus",
				"Shopping", "shopping-bag", "Housing", "house", "Education", "book-open",
				"Healthcare", "heart-pulse", "Entertainment", "film", "Bills", "receipt", "Other", "ellipsis"));
		create(user, TransactionType.INCOME, Map.of("Salary", "wallet", "Freelance", "laptop",
				"Investments", "trending-up", "Gifts", "gift", "Other", "ellipsis"));
	}

	private void create(User user, TransactionType type, Map<String, String> names) {
		categories.saveAll(names.entrySet().stream()
				.map(entry -> new Category(user, entry.getKey(), type, null, entry.getValue())).toList());
	}
}
