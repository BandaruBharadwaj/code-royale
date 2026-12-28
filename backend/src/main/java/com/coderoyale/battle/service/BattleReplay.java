package com.coderoyale.battle.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.coderoyale.battle.domain.EndReason;
import com.coderoyale.battle.domain.MatchType;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.submission.domain.SubmissionStatus;

/**
 * Everything that happened in a battle. Both players see the code of both.
 *
 * @param outcome for you
 */
public record BattleReplay(UUID id, MatchType matchType, Difficulty difficulty, String question, String questionTitle,
		Instant startsAt, Instant endedAt, Instant deadlineAt, Outcome outcome, EndReason endReason, Side you,
		Side opponent) {

	/** @param codes everything the player has sent, the oldest first */
	public record Side(String username, String displayName, String avatarKey, int points, List<Code> codes) {
	}

	/**
	 * @param testsPassed empty if the sandbox could not check it
	 * @param points what the player had after this code
	 */
	public record Code(Instant receivedAt, SubmissionStatus status, Integer testsPassed, Integer testsTotal,
			Integer runtimeMs, int points, String sourceCode) {
	}

}
