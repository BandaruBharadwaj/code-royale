package com.coderoyale.submission.service;

import java.time.Instant;

/**
 * Code that a player has sent in a battle. The opponent may see this too, so it never contains
 * more than the number of passed tests.
 *
 * @param checked false while the sandbox is working on it
 * @param testsPassed empty until it is checked, and if the sandbox could not check it
 */
public record Attempt(Long participantId, Instant receivedAt, boolean checked, Integer testsPassed) {

	boolean hasFailed() {
		return this.checked && this.testsPassed == null;
	}

}
