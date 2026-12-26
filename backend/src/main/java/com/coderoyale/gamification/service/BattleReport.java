package com.coderoyale.gamification.service;

import java.util.UUID;

import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.domain.Standing;

/**
 * How a battle ended for one player.
 *
 * @param counts false if the two have met too often, so that this battle was only for fun
 * @param opponentAhead by how many points the opponent's rating was higher before the battle
 */
public record BattleReport(UUID battleId, Long questionId, Difficulty difficulty, Outcome outcome, Standing standing,
		boolean counts, int opponentAhead) {
}
