package com.coderoyale.question.service;

import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.Topic;

/** One line in the list of questions. */
public record QuestionSummary(String slug, String title, Difficulty difficulty, Topic topic) {

	static QuestionSummary of(CodingQuestion question) {
		return new QuestionSummary(question.getSlug(), question.getTitle(), question.getDifficulty(),
				question.getTopic());
	}

}
