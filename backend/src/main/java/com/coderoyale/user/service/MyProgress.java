package com.coderoyale.user.service;

import java.time.Instant;

/** Everything that a player has collected. Only the player sees the coins. */
public record MyProgress(Progress progress, int coins, Streak streak) {

	/**
	 * Days in a row with a solved question.
	 *
	 * @param days 0 if the player has missed a day
	 * @param countedToday whether today is one of these days already
	 * @param dayEndsAt until when the player can solve something today
	 */
	public record Streak(int days, int best, boolean countedToday, Instant dayEndsAt) {
	}

}
