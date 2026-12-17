package com.fintrack.api;

import java.net.URI;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import com.fintrack.dto.LedgerDtos.PageView;
import com.fintrack.dto.PlanningDtos.*;
import com.fintrack.service.PlanningService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class PlanningController {
	private final PlanningService planning;

	PlanningController(PlanningService planning) {
		this.planning = planning;
	}

	@GetMapping("/budgets")
	List<BudgetView> budgets(@AuthenticationPrincipal UUID owner, @RequestParam(required = false) YearMonth month) {
		return planning.budgets(owner, month);
	}

	@PostMapping("/budgets")
	ResponseEntity<BudgetView> createBudget(@AuthenticationPrincipal UUID owner, @Valid @RequestBody BudgetInput input) {
		var row = planning.createBudget(owner, input);
		return ResponseEntity.created(URI.create("/api/v1/budgets/" + row.id())).body(row);
	}

	@GetMapping("/budgets/{id}")
	BudgetView budget(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		return planning.budgetById(owner, id);
	}

	@PutMapping("/budgets/{id}")
	BudgetView updateBudget(@AuthenticationPrincipal UUID owner, @PathVariable UUID id,
			@Valid @RequestBody BudgetInput input) {
		return planning.updateBudget(owner, id, input);
	}

	@DeleteMapping("/budgets/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteBudget(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		planning.deleteBudget(owner, id);
	}

	@GetMapping("/goals")
	PageView<GoalView> goals(@AuthenticationPrincipal UUID owner,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return planning.goals(owner, page, size);
	}

	@PostMapping("/goals")
	ResponseEntity<GoalView> createGoal(@AuthenticationPrincipal UUID owner, @Valid @RequestBody GoalInput input) {
		var row = planning.createGoal(owner, input);
		return ResponseEntity.created(URI.create("/api/v1/goals/" + row.id())).body(row);
	}

	@GetMapping("/goals/{id}")
	GoalView goal(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		return planning.goalById(owner, id);
	}

	@PutMapping("/goals/{id}")
	GoalView updateGoal(@AuthenticationPrincipal UUID owner, @PathVariable UUID id, @Valid @RequestBody GoalInput input) {
		return planning.updateGoal(owner, id, input);
	}

	@DeleteMapping("/goals/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteGoal(@AuthenticationPrincipal UUID owner, @PathVariable UUID id) {
		planning.deleteGoal(owner, id);
	}

	@GetMapping("/goals/{id}/contributions")
	PageView<ContributionView> contributions(@AuthenticationPrincipal UUID owner, @PathVariable UUID id,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return planning.contributions(owner, id, page, size);
	}

	@PostMapping("/goals/{id}/contributions")
	@ResponseStatus(HttpStatus.CREATED)
	ContributionView addContribution(@AuthenticationPrincipal UUID owner, @PathVariable UUID id,
			@Valid @RequestBody ContributionInput input) {
		return planning.addContribution(owner, id, input);
	}
}
