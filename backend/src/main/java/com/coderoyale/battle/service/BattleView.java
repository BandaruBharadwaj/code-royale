package com.coderoyale.battle.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.domain.EndReason;
import com.coderoyale.battle.domain.MatchType;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.gamification.service.Reward;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.service.QuestionDetails;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.domain.Score;
import com.coderoyale.submission.service.SubmissionView;
import com.coderoyale.user.service.PlayerCard;

/**
 * A battle as one of its players sees it. This is always the whole battle, so a browser that
 * was offline for a moment misses nothing.
 *
 * @param revision goes up with every change, so that a late answer cannot replace a newer one
 * @param inviteCode only for battles against a friend
 * @param expiresAt until when the lobby or the ready check waits
 * @param startsAt empty until both players are ready
 * @param deadlineAt empty until the battle has started
 * @param clinchedAt when the battle ends early, because from then on nobody can overtake the player who
 * has solved it. Empty if that does not happen before the deadline
 * @param endedAt when playing stopped
 * @param serverTime lets the browser show the right time even if its own clock is wrong
 * @param question empty until the battle has started, because nobody may read it before
 * @param opponent empty until the friend has joined
 * @param work your own code, which your opponent never sees. Empty until the battle has started
 * @param result empty until the battle is decided
 * @param rematchOffered whether the opponent waits for you in a new lobby
 */
public record BattleView(UUID id, int revision, MatchType matchType, BattleStatus status, Difficulty difficulty,
		String inviteCode, Instant expiresAt, Instant startsAt, Instant deadlineAt, Instant clinchedAt,
		Instant endedAt, Instant serverTime, QuestionDetails question, Player you, Player opponent, Work work,
		Result result, boolean rematchOffered) {

	/**
	 * @param rating empty for the computer
	 * @param attempts everything the player has sent in this battle, the oldest first
	 */
	public record Player(String username, String displayName, String avatarKey, Integer rating, ParticipantState state,
			List<Attempt> attempts) {

		static Player of(PlayerCard card, ParticipantState state, List<Attempt> attempts) {
			return new Player(card.username(), card.displayName(), card.avatarKey(), card.rating(), state, attempts);
		}

	}

	/**
	 * Both players see this, so never add more than the number of passed tests.
	 *
	 * @param checked false while the sandbox is working on it
	 * @param testsPassed empty until it is checked, and if the sandbox could not check it
	 */
	public record Attempt(Instant receivedAt, boolean checked, Integer testsPassed) {
	}

	/**
	 * @param submissionsLeft how many times you can still send code
	 * @param nextSubmissionAt empty if you have sent nothing yet
	 * @param lastSubmission what you sent last, with its verdict
	 */
	public record Work(int submissionsLeft, Instant nextSubmissionAt, SubmissionView lastSubmission) {
	}

	/**
	 * How the battle ended for you.
	 *
	 * @param reward XP, achievements, a new level or a new rank
	 */
	public record Result(Outcome outcome, EndReason endReason, Points you, Points opponent, Reward reward) {
	}

	/**
	 * @param ratingBefore empty if the battle did not count, because you played against the computer or too often
	 * against the same player
	 */
	public record Points(int total, int correctness, int time, int efficiency, Integer ratingBefore,
			Integer ratingAfter) {

		static Points of(BattleParticipant player) {
			Score score = player.getScore();
			return new Points(score.total(), score.correctness(), score.time(), score.efficiency(),
					player.getRatingBefore(), player.getRatingAfter());
		}

	}

}
