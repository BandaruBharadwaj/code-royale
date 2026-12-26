package com.coderoyale.question.service;

import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.Topic;

/** What other modules may know about a question. The id is only for our own code. */
public record QuestionLabel(Long id, String slug, String title, Difficulty difficulty, Topic topic) {

	static QuestionLabel of(CodingQuestion question) {
		return new QuestionLabel(question.getId(), question.getSlug(), question.getTitle(), question.getDifficulty(),
				question.getTopic());
	}

}
