package com.coderoyale.matchmaking.service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.battle.service.AlreadyInBattleException;
import com.coderoyale.battle.service.BattleService;
import com.coderoyale.battle.service.ReadyCheckFailedEvent;
import com.coderoyale.common.AttemptLimiter;
import com.coderoyale.matchmaking.service.SearchView.State;
import com.coderoyale.matchmaking.service.WaitingLine.Gone;
import com.coderoyale.matchmaking.service.WaitingLine.Matched;
import com.coderoyale.matchmaking.service.WaitingLine.Pairing;
import com.coderoyale.matchmaking.service.WaitingLine.Waiting;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.user.service.UserService;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Finds a random opponent. The browser asks every second or two how the search is going, and each
 * of these questions also looks for an opponent. So a search ends by itself when the page is closed.
 */
@Service
public class MatchmakingService {

	private static final int SEARCHES_PER_MINUTE = 20;

	private final WaitingLine line;

	private final BattleService battles;

	private final UserService users;

	private final AttemptLimiter limiter;

	private final Clock clock;

	MatchmakingService(WaitingLine line, BattleService battles, UserService users, AttemptLimiter limiter,
			Clock clock) {
		this.line = line;
		this.battles = battles;
		this.users = users;
		this.limiter = limiter;
		this.clock = clock;
	}

	public SearchView start(Long userId, Difficulty difficulty) {
		this.limiter.count("search " + userId, SEARCHES_PER_MINUTE, Duration.ofMinutes(1));
		int rating = this.users.getActivePlayer(userId).rating();
		this.battles.requireQuestion(difficulty);
		if (this.battles.findCurrentId(userId).isPresent()) {
			throw new AlreadyInBattleException();
		}
		this.line.join(userId, difficulty, rating);
		return search(userId);
	}

	public SearchView search(Long userId) {
		Optional<UUID> battle = this.battles.findCurrentId(userId);
		if (battle.isPresent()) {
			return inBattle(battle.get());
		}
		return switch (this.line.search(userId)) {
			case Waiting waiting -> new SearchView(State.WAITING, waiting.difficulty(), waiting.since(),
					Math.max(0, waiting.rating() - waiting.range()), waiting.rating() + waiting.range(),
					this.clock.instant(), null);
			case Pairing pairing -> waitingForBattle();
			case Matched matched -> startBattle(userId, matched);
			case Gone gone -> new SearchView(State.NOT_WAITING, null, null, null, null, this.clock.instant(), null);
		};
	}

	public void stop(Long userId) {
		this.line.leave(userId);
	}

	private SearchView startBattle(Long userId, Matched match) {
		try {
			this.battles.startRandomBattle(match.difficulty(), userId, match.opponent());
			this.line.paired(userId);
			this.line.paired(match.opponent());
		}
		catch (RuntimeException ex) {
			// One of the two has opened a lobby in the meantime, or the database does not answer
			for (Long player : List.of(userId, match.opponent())) {
				if (isFree(player)) {
					this.line.comeBack(player);
				}
			}
			if (!(ex instanceof AlreadyInBattleException)) {
				throw ex;
			}
		}
		return this.battles.findCurrentId(userId).map(this::inBattle).orElseGet(this::waitingForBattle);
	}

	private boolean isFree(Long userId) {
		try {
			return this.battles.findCurrentId(userId).isEmpty();
		}
		catch (RuntimeException ex) {
			// If the player has a battle after all, the database refuses the next one
			return true;
		}
	}

	/** The player who was there does not have to start again at the end of the line. */
	@EventListener
	void comeBack(ReadyCheckFailedEvent event) {
		event.stillInterested().forEach(this.line::comeBack);
	}

	private SearchView inBattle(UUID battleId) {
		return new SearchView(State.IN_BATTLE, null, null, null, null, this.clock.instant(), battleId);
	}

	private SearchView waitingForBattle() {
		return new SearchView(State.WAITING, null, null, null, null, this.clock.instant(), null);
	}

}
