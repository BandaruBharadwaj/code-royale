package com.coderoyale.question.service;

import java.util.List;

import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.Topic;

/**
 * What a player sees while solving a question. Never add the reference solution or anything
 * about the hidden tests except their number.
 */
public record QuestionDetails(String slug, String title, Difficulty difficulty, Topic topic, String statement,
		String starterCode, long timeLimitMs, List<Example> examples, int hiddenTests) {

	/** A public test. The values are texts, ready to be shown. */
	public record Example(List<Argument> arguments, String expected) {
	}

	public record Argument(String name, String value) {
	}

}
