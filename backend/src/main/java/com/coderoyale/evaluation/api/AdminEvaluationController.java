package com.coderoyale.evaluation.api;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.service.ReferenceCheck;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** SecurityConfiguration lets only admins reach addresses below /api/v1/admin. */
@RestController
@RequestMapping("/api/v1/admin/questions")
@Tag(name = "Questions, for admins")
class AdminEvaluationController {

	private final ReferenceCheck referenceCheck;

	AdminEvaluationController(ReferenceCheck referenceCheck) {
		this.referenceCheck = referenceCheck;
	}

	@PostMapping("/{id}/verify")
	@Operation(summary = "Run our solution on all tests. Needed before publishing")
	Evaluation verify(@PathVariable Long id, @AuthenticationPrincipal Jwt token) {
		return this.referenceCheck.check(id, Long.valueOf(token.getSubject()));
	}

}
