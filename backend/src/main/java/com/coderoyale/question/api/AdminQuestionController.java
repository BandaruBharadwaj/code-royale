package com.coderoyale.question.api;

import java.util.List;

import com.coderoyale.question.service.AdminQuestion;
import com.coderoyale.question.service.AdminQuestionSummary;
import com.coderoyale.question.service.QuestionAdminService;
import com.coderoyale.question.service.QuestionDraft;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** SecurityConfiguration lets only admins reach addresses below /api/v1/admin. */
@RestController
@RequestMapping("/api/v1/admin/questions")
@Tag(name = "Questions, for admins")
class AdminQuestionController {

	private final QuestionAdminService questions;

	AdminQuestionController(QuestionAdminService questions) {
		this.questions = questions;
	}

	@GetMapping
	@Operation(summary = "All questions, with drafts and archived ones")
	List<AdminQuestionSummary> list() {
		return this.questions.list();
	}

	@GetMapping("/{id}")
	@Operation(summary = "One question with hidden tests and our solution")
	AdminQuestion show(@PathVariable Long id) {
		return this.questions.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Create a draft")
	AdminQuestion create(@Valid @RequestBody QuestionDraft draft) {
		return this.questions.create(draft);
	}

	@PutMapping("/{id}")
	@Operation(summary = "Change a question that is not published")
	AdminQuestion edit(@PathVariable Long id, @Valid @RequestBody QuestionDraft draft) {
		return this.questions.edit(id, draft);
	}

	@PostMapping("/{id}/publish")
	@Operation(summary = "Show a question to players")
	AdminQuestion publish(@PathVariable Long id) {
		return this.questions.publish(id);
	}

	@PostMapping("/{id}/archive")
	@Operation(summary = "Take a question away from players")
	AdminQuestion archive(@PathVariable Long id) {
		return this.questions.archive(id);
	}

}
