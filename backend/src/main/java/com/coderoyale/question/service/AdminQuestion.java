package com.coderoyale.question.service;

import com.coderoyale.question.domain.QuestionStatus;

/** A question with all its secrets. Only for admins. */
public record AdminQuestion(Long id, QuestionStatus status, String starterCode, QuestionDraft content) {

	@Override
	public String toString() {
		return "AdminQuestion[" + this.id + "]";
	}

}
