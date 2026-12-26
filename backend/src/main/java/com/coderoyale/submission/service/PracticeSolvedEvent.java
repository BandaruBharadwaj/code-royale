package com.coderoyale.submission.service;

import java.time.Instant;
import java.util.UUID;

/**
 * Code from practice has passed all tests. Listeners work in the same transaction, so the verdict
 * and what the player gets for it are saved together.
 *
 * @param receivedAt when the player sent the code
 */
public record PracticeSolvedEvent(UUID submissionId, Long userId, Long questionId, Instant receivedAt) {
}
