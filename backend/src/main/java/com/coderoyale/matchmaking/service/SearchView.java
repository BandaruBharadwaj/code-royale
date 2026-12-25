package com.coderoyale.matchmaking.service;

import java.time.Instant;
import java.util.UUID;

import com.coderoyale.question.domain.Difficulty;

/**
 * How the search for an opponent is going.
 *
 * @param difficulty empty unless the state is WAITING, like the next three values
 * @param ratingFrom the lowest rating that fits at the moment
 * @param battleId only if the state is IN_BATTLE
 */
public record SearchView(State state, Difficulty difficulty, Instant since, Integer ratingFrom, Integer ratingTo,
		Instant serverTime, UUID battleId) {

	/** IN_BATTLE includes ready checks and lobbies. */
	public enum State {

		NOT_WAITING, WAITING, IN_BATTLE

	}

}
