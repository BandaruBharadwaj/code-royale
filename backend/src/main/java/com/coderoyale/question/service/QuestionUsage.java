package com.coderoyale.question.service;

/**
 * Tells whether players have sent code for a question. The answer comes from the submission
 * module, which knows this module, but not the other way round.
 */
public interface QuestionUsage {

	boolean isUsed(Long questionId);

}
