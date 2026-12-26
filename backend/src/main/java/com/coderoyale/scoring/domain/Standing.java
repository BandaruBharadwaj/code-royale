package com.coderoyale.scoring.domain;

import java.time.Instant;

/**
 * What a player has reached in a battle so far.
 *
 * @param score the points of the best code
 * @param solvedAt when that code arrived. Empty if it does not pass every test
 * @param wrongCodes how much code did not pass every test
 */
public record Standing(Score score, Instant solvedAt, int wrongCodes) {

	public boolean hasSolved() {
		return this.solvedAt != null;
	}

	/** Of two correct solutions with the same points, the one that arrived first is better. */
	public boolean isBetterThan(Standing other) {
		if (this.score.total() != other.score.total()) {
			return this.score.total() > other.score.total();
		}
		return hasSolved() && other.hasSolved() && this.solvedAt.isBefore(other.solvedAt);
	}

}
