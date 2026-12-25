package com.coderoyale.question.api;

import java.util.List;

import com.coderoyale.question.service.QuestionDetails;
import com.coderoyale.question.service.QuestionService;
import com.coderoyale.question.service.QuestionSummary;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/questions")
@Tag(name = "Questions")
class QuestionController {

	private final QuestionService questions;

	QuestionController(QuestionService questions) {
		this.questions = questions;
	}

	@GetMapping
	@Operation(summary = "All questions for practice")
	List<QuestionSummary> list() {
		return this.questions.listPublished();
	}

	@GetMapping("/{slug}")
	@Operation(summary = "One question with starter code and public tests")
	QuestionDetails show(@PathVariable String slug) {
		return this.questions.getPublished(slug);
	}

}
