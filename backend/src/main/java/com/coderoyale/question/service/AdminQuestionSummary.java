package com.coderoyale.question.service;

import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.QuestionStatus;
import com.coderoyale.question.domain.Topic;

/** One line in the admins' list. */
public record AdminQuestionSummary(Long id, String slug, String title, Difficulty difficulty, Topic topic,
		QuestionStatus status, int publicTests, int hiddenTests) {
}
