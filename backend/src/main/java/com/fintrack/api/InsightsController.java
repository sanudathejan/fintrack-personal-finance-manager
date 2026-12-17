package com.fintrack.api;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import com.fintrack.dto.InsightDtos.CategoryAnalytics;
import com.fintrack.dto.InsightDtos.Dashboard;
import com.fintrack.dto.InsightDtos.MonthlyAnalytics;
import com.fintrack.enums.TransactionType;
import com.fintrack.service.InsightsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class InsightsController {
	private final InsightsService insights;

	InsightsController(InsightsService insights) {
		this.insights = insights;
	}

	@GetMapping("/dashboard")
	Dashboard dashboard(@AuthenticationPrincipal UUID owner, @RequestParam(required = false) YearMonth month) {
		return insights.dashboard(owner, month);
	}

	@GetMapping("/analytics/monthly")
	MonthlyAnalytics monthly(@AuthenticationPrincipal UUID owner, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return insights.monthly(owner, from, to);
	}

	@GetMapping("/analytics/categories")
	CategoryAnalytics categories(@AuthenticationPrincipal UUID owner, @RequestParam(defaultValue = "EXPENSE") TransactionType type,
			@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
		return insights.categories(owner, type, from, to);
	}
}
