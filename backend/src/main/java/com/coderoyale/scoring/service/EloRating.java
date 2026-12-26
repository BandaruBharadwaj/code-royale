package com.coderoyale.scoring.service;

import com.coderoyale.scoring.domain.Outcome;

/**
 * The rating system known from chess. Whoever beats a stronger player gains more, and one player
 * always gains what the other one loses.
 */
public final class EloRating {

	/** The most that one battle can change. Usual for players whose strength is not known well yet. */
	private static final int MOST = 32;

	private EloRating() {
	}

	/** How many points a player gains. Below 0 after a loss, and after a draw against a weaker player. */
	public static int change(int rating, int opponentRating, Outcome outcome) {
		double expected = 1 / (1 + Math.pow(10, (opponentRating - rating) / 400.0));
		double reached = switch (outcome) {
			case WIN -> 1;
			case DRAW -> 0.5;
			case LOSS -> 0;
		};
		// Unlike Math.round, this treats both players in the same way
		return (int) Math.rint(MOST * (reached - expected));
	}

}
