package com.coderoyale.battle.service;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.repository.BattleParticipantRepository;
import com.coderoyale.battle.repository.BattleRepository;
import com.coderoyale.battle.repository.BattleResultRepository;
import com.coderoyale.battle.service.BattleView.Player;
import com.coderoyale.battle.service.BattleView.Points;
import com.coderoyale.battle.service.BattleView.Result;
import com.coderoyale.battle.service.BattleView.Work;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.gamification.service.RewardService;
import com.coderoyale.question.service.QuestionService;
import com.coderoyale.submission.service.Attempt;
import com.coderoyale.submission.service.BattleCodeService;
import com.coderoyale.submission.service.BattleCodeService.Limits;
import com.coderoyale.user.service.PlayerCard;
import com.coderoyale.user.service.UserService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Decides what a player may see of a battle. */
@Component
class BattleViews {

	private final BattleRepository battles;

	private final BattleParticipantRepository participants;

	private final BattleResultRepository results;

	private final QuestionService questions;

	private final BattleCodeService code;

	private final UserService users;

	private final RewardService rewards;

	private final Clock clock;

	BattleViews(BattleRepository battles, BattleParticipantRepository participants, BattleResultRepository results,
			QuestionService questions, BattleCodeService code, UserService users, RewardService rewards, Clock clock) {
		this.battles = battles;
		this.participants = participants;
		this.results = results;
		this.questions = questions;
		this.code = code;
		this.users = users;
		this.rewards = rewards;
		this.clock = clock;
	}

	/** The battle as every player in it sees it, by user. */
	@Transactional(readOnly = true)
	public Map<Long, BattleView> ofAll(UUID id) {
		Battle battle = this.battles.findById(id).orElseThrow(BattleViews::notFound);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		return players.stream()
			.map(BattleParticipant::getUserId)
			.collect(Collectors.toMap((userId) -> userId, (userId) -> of(battle, players, userId)));
	}

	BattleView of(Battle battle, List<BattleParticipant> players, Long userId) {
		BattleParticipant me = find(players, userId);
		Map<Long, PlayerCard> cards = this.users
			.getPlayers(players.stream().map(BattleParticipant::getUserId).toList());
		boolean started = battle.hasStarted();
		Map<Long, List<Attempt>> attempts = started
				? this.code.findAttempts(players.stream().map(BattleParticipant::getId).toList())
					.stream()
					.collect(Collectors.groupingBy(Attempt::participantId))
				: Map.of();
		Player opponent = players.stream()
			.filter((player) -> player != me)
			.findFirst()
			.map((player) -> player(player, cards, attempts))
			.orElse(null);
		return new BattleView(battle.getId(), battle.getRevision(), battle.getMatchType(), battle.getStatus(),
				battle.getDifficulty(), battle.getInviteCode(), battle.getExpiresAt(), battle.getStartsAt(),
				started ? battle.getDeadlineAt() : null, battle.getClinchedAt(), battle.getEndedAt(),
				this.clock.instant(),
				started ? this.questions.getForBattle(battle.getQuestionId()) : null, player(me, cards, attempts),
				opponent, started ? work(me, attempts.getOrDefault(me.getId(), List.of())) : null,
				result(battle, players, me), isRematchOffered(battle, me));
	}

	/** Battles that ended before there were points have no result. */
	private Result result(Battle battle, List<BattleParticipant> players, BattleParticipant me) {
		if (battle.getStatus() != BattleStatus.COMPLETED) {
			return null;
		}
		BattleParticipant opponent = players.stream().filter((player) -> player != me).findFirst().orElseThrow();
		return this.results.findByBattleId(battle.getId())
			.map((result) -> new Result(result.getOutcomeFor(me.getUserId()), result.getEndReason(),
					Points.of(me), Points.of(opponent), this.rewards.getForBattle(me.getUserId(), battle.getId())))
			.orElse(null);
	}

	/** Whether the opponent waits in a new lobby. */
	private boolean isRematchOffered(Battle battle, BattleParticipant me) {
		if (battle.getStatus() != BattleStatus.COMPLETED && battle.getStatus() != BattleStatus.VOID) {
			return false;
		}
		return this.battles.findRematch(battle.getId())
			.filter((rematch) -> rematch.getStatus() == BattleStatus.LOBBY && !rematch.isExpiredAt(this.clock.instant()))
			.map((rematch) -> this.participants.findByBattleIdOrderById(rematch.getId()))
			.filter((players) -> players.stream().noneMatch((player) -> player.getUserId().equals(me.getUserId())))
			.isPresent();
	}

	/** For somebody who does not belong to the battle yet. */
	Player ofPlayer(BattleParticipant player) {
		return player(player, this.users.getPlayers(List.of(player.getUserId())), Map.of());
	}

	private static Player player(BattleParticipant player, Map<Long, PlayerCard> cards,
			Map<Long, List<Attempt>> attempts) {
		return Player.of(cards.get(player.getUserId()), player.getState(),
				attempts.getOrDefault(player.getId(), List.of())
					.stream()
					.map((attempt) -> new BattleView.Attempt(attempt.receivedAt(), attempt.checked(),
							attempt.testsPassed()))
					.toList());
	}

	private Work work(BattleParticipant me, List<Attempt> attempts) {
		Limits limits = this.code.limitsAfter(attempts);
		return new Work(limits.left(), limits.nextAt(),
				attempts.isEmpty() ? null : this.code.findLast(me.getId()).orElse(null));
	}

	/** Battles of other players look like unknown ones. */
	static BattleParticipant find(List<BattleParticipant> players, Long userId) {
		return players.stream()
			.filter((player) -> player.getUserId().equals(userId))
			.findFirst()
			.orElseThrow(BattleViews::notFound);
	}

	static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "There is no battle at this address.");
	}

}
