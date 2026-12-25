package com.coderoyale.question.service;

import com.coderoyale.question.domain.QuestionStatus;

/**
 * A question with all its secrets. Only for admins.
 *
 * @param referenceTimeMs empty until our solution has passed every test in the sandbox
 */
public record AdminQuestion(Long id, QuestionStatus status, String starterCode,
		Integer referenceTimeMs, QuestionDraft content) {

	@Override
	public String toString() {
		return "AdminQuestion[" + this.id + "]";
	}

}
