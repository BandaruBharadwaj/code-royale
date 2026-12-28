package com.coderoyale.battle.service;

import java.time.Instant;
import java.util.UUID;

import com.coderoyale.battle.domain.MatchType;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.scoring.domain.Outcome;

/**
 * One line in the list of your last battles.
 *
 * @param outcome for you
 * @param ratingChange empty if the battle did not count
 */
public record FinishedBattle(UUID id, MatchType matchType, Difficulty difficulty, String questionTitle,
		Instant completedAt, Outcome outcome, int points, int opponentPoints, Integer ratingChange,
		String opponentUsername, String opponentName, String opponentAvatarKey) {
}
