package com.coderoyale.matchmaking.service;

import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

import com.coderoyale.battle.service.BattleService;
import com.coderoyale.battle.service.BattleView;
import com.coderoyale.battle.service.Challenge;
import com.coderoyale.common.AttemptLimiter;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.user.service.UserService;

import org.springframework.stereotype.Service;

/** Battles against a friend, who gets a link with an invite code. */
@Service
public class ChallengeService {

	private static final int CHALLENGES_PER_MINUTE = 10;

	private static final int WRONG_CODES_PER_MINUTE = 20;

	private final BattleService battles;

	private final WaitingLine line;

	private final UserService users;

	private final AttemptLimiter limiter;

	ChallengeService(BattleService battles, WaitingLine line, UserService users, AttemptLimiter limiter) {
		this.battles = battles;
		this.line = line;
		this.users = users;
		this.limiter = limiter;
	}

	public BattleView create(Long userId, Difficulty difficulty) {
		this.limiter.count("challenge " + userId, CHALLENGES_PER_MINUTE, Duration.ofMinutes(1));
		this.users.getActivePlayer(userId);
		this.line.leave(userId);
		return this.battles.openLobby(userId, difficulty);
	}

	public BattleView startAgainstComputer(Long userId, Difficulty difficulty) {
		this.limiter.count("challenge " + userId, CHALLENGES_PER_MINUTE, Duration.ofMinutes(1));
		this.users.getActivePlayer(userId);
		BattleView battle = this.battles.startAgainstComputer(userId, this.users.getComputerId(), difficulty);
		this.line.leave(userId);
		return battle;
	}

	public Challenge get(Long userId, String inviteCode) {
		return countWrongCodes(userId, () -> this.battles.getChallenge(userId, clean(inviteCode)));
	}

	public BattleView join(Long userId, String inviteCode) {
		this.users.getActivePlayer(userId);
		return countWrongCodes(userId, () -> {
			BattleView battle = this.battles.joinLobby(userId, clean(inviteCode));
			this.line.leave(userId);
			return battle;
		});
	}

	/** Works like a challenge, but nobody has to send a link. */
	public BattleView rematch(Long userId, UUID battleId) {
		this.limiter.count("challenge " + userId, CHALLENGES_PER_MINUTE, Duration.ofMinutes(1));
		this.users.getActivePlayer(userId);
		BattleView battle = this.battles.rematch(userId, battleId);
		this.line.leave(userId);
		return battle;
	}

	/** Counts before trying, so many guesses at the same moment cannot slip through together. */
	private <T> T countWrongCodes(Long userId, Supplier<T> attempt) {
		String key = "invite code " + userId;
		this.limiter.count(key, WRONG_CODES_PER_MINUTE, Duration.ofMinutes(1));
		T result = attempt.get();
		this.limiter.takeBack(key);
		return result;
	}

	private static String clean(String inviteCode) {
		return inviteCode.strip().toUpperCase(Locale.ROOT);
	}

}
