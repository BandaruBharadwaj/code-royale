package com.coderoyale.submission.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.coderoyale.submission.domain.SubmissionStatus;

/**
 * A player's own submission. It contains nothing that the program printed or returned, because the
 * program has seen the hidden tests.
 *
 * @param compilerMessage only for COMPILE_ERROR
 * @param tests empty until the submission is judged
 */
public record SubmissionView(UUID id, String question, SubmissionStatus status, Instant receivedAt,
		String compilerMessage, Integer testsPassed, Integer testsTotal, Integer runtimeMs, Integer memoryKb,
		List<TestView> tests) {

	public record TestView(boolean hidden, boolean passed) {
	}

}
