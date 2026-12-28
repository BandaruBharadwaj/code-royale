package com.coderoyale.submission.service;

import java.time.Instant;

import com.coderoyale.submission.domain.SubmissionStatus;

/**
 * Code from a battle with its verdict. While the battle is running, nobody but its player may see it.
 *
 * @param testsPassed empty if the sandbox could not check it
 */
public record SentCode(Long participantId, Instant receivedAt, SubmissionStatus status, Integer testsPassed,
		Integer testsTotal, Integer runtimeMs, String sourceCode) {
}
