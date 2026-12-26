package com.coderoyale.scoring.domain;

import java.time.Instant;

/**
 * What the sandbox found out about code that a player has sent in a battle.
 *
 * @param cpuMillis how long the program worked. Empty if nobody measured it
 */
public record JudgedCode(Instant receivedAt, int publicPassed, int publicTests, int hiddenPassed, int hiddenTests,
		Integer cpuMillis) {

	public boolean isCorrect() {
		return this.publicPassed == this.publicTests && this.hiddenPassed == this.hiddenTests;
	}

}
