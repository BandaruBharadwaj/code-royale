package com.coderoyale.question.service;

/**
 * Tells whether players use a question or have sent code for it. The answers come from the
 * battle and submission modules, which know this module, but not the other way round.
 */
public interface QuestionUsage {

	boolean isUsed(Long questionId);

}
