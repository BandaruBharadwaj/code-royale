package com.coderoyale.submission.api;

import java.util.List;
import java.util.UUID;

import com.coderoyale.submission.service.PracticeService;
import com.coderoyale.submission.service.RunView;
import com.coderoyale.submission.service.SubmissionView;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Practice")
class PracticeController {

	private final PracticeService practice;

	PracticeController(PracticeService practice) {
		this.practice = practice;
	}

	@PostMapping("/questions/{slug}/run")
	@Operation(summary = "Try code on the public tests. Nothing is saved")
	RunView run(@PathVariable String slug, @Valid @RequestBody CodeRequest request,
			@AuthenticationPrincipal Jwt token) {
		return this.practice.run(userId(token), slug, request.sourceCode());
	}

	@PostMapping("/questions/{slug}/submissions")
	@ResponseStatus(HttpStatus.ACCEPTED)
	@Operation(summary = "Send code for judging with all tests. Ask for the verdict with its id")
	SubmissionView submit(@PathVariable String slug, @RequestHeader("Idempotency-Key") UUID idempotencyKey,
			@Valid @RequestBody CodeRequest request, @AuthenticationPrincipal Jwt token) {
		return this.practice.submit(userId(token), slug, idempotencyKey.toString(), request.sourceCode());
	}

	@GetMapping("/submissions/{id}")
	@Operation(summary = "One of your own submissions")
	SubmissionView show(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.practice.get(userId(token), id);
	}

	@GetMapping("/practice/solved")
	@Operation(summary = "The slugs of the questions that you have solved in practice")
	List<String> solved(@AuthenticationPrincipal Jwt token) {
		return this.practice.findSolved(userId(token));
	}

	private static Long userId(Jwt token) {
		return Long.valueOf(token.getSubject());
	}

}
