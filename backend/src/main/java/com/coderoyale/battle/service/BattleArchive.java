package com.coderoyale.battle.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleResult;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.repository.BattleParticipantRepository;
import com.coderoyale.battle.repository.BattleRepository;
import com.coderoyale.battle.repository.BattleResultRepository;
import com.coderoyale.battle.service.BattleReplay.Code;
import com.coderoyale.battle.service.BattleReplay.Side;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.question.service.QuestionLabel;
import com.coderoyale.question.service.QuestionService;
import com.coderoyale.submission.service.BattleCodeService;
import com.coderoyale.submission.service.SentCode;
import com.coderoyale.user.service.PlayerCard;
import com.coderoyale.user.service.UserService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Battles that are over. Only here, players see the code of their opponent. */
@Service
public class BattleArchive {

	private static final int LAST_BATTLES = 20;

	private final BattleRepository battles;

	private final BattleParticipantRepository participants;

	private final BattleResultRepository results;

	private final BattleReferee referee;

	private final BattleCodeService code;

	private final QuestionService questions;

	private final UserService users;

	BattleArchive(BattleRepository battles, BattleParticipantRepository participants, BattleResultRepository results,
			BattleReferee referee, BattleCodeService code, QuestionService questions, UserService users) {
		this.battles = battles;
		this.participants = participants;
		this.results = results;
		this.referee = referee;
		this.code = code;
		this.questions = questions;
		this.users = users;
	}

	/** The last battles of a player, the newest first. */
	@Transactional(readOnly = true)
	public List<FinishedBattle> findLast(Long userId) {
		List<BattleParticipant> mine = this.participants.findLastFinished(userId, LAST_BATTLES);
		List<UUID> ids = mine.stream().map((player) -> player.getBattle().getId()).toList();
		Map<UUID, BattleResult> results = this.results.findByBattleIdIn(ids)
			.stream()
			.collect(Collectors.toMap((result) -> result.getBattle().getId(), Function.identity()));
		Map<UUID, BattleParticipant> opponents = this.participants.findByBattleIdInOrderById(ids)
			.stream()
			.filter((player) -> !player.getUserId().equals(userId))
			.collect(Collectors.toMap((player) -> player.getBattle().getId(), Function.identity()));
		Map<Long, PlayerCard> cards = this.users
			.getPlayers(opponents.values().stream().map(BattleParticipant::getUserId).distinct().toList());
		Map<Long, QuestionLabel> labels = this.questions
			.getLabels(mine.stream().map((player) -> player.getBattle().getQuestionId()).distinct().toList())
			.stream()
			.collect(Collectors.toMap(QuestionLabel::id, Function.identity()));
		return mine.stream()
			// Battles that ended before there were points have no result
			.filter((player) -> results.containsKey(player.getBattle().getId()))
			.map((player) -> {
				Battle battle = player.getBattle();
				BattleParticipant opponent = opponents.get(battle.getId());
				PlayerCard card = cards.get(opponent.getUserId());
				return new FinishedBattle(battle.getId(), battle.getMatchType(), battle.getDifficulty(),
						labels.get(battle.getQuestionId()).title(), battle.getCompletedAt(),
						results.get(battle.getId()).getOutcomeFor(userId), player.getScore().total(),
						opponent.getScore().total(),
						(player.getRatingAfter() != null) ? player.getRatingAfter() - player.getRatingBefore() : null,
						card.username(), card.displayName(), card.avatarKey());
			})
			.toList();
	}

	/** Refuses every battle that could still be played, so nobody can read the opponent's code too early. */
	@Transactional(readOnly = true)
	public BattleReplay getReplay(Long userId, UUID id) {
		Battle battle = this.battles.findById(id).orElseThrow(BattleViews::notFound);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		BattleParticipant me = BattleViews.find(players, userId);
		BattleResult result = this.results.findByBattleId(id).orElse(null);
		if (battle.getStatus() != BattleStatus.COMPLETED || result == null) {
			throw new ApiException(HttpStatus.CONFLICT, "Only battles with a result have a replay.");
		}
		BattleParticipant opponent = players.stream().filter((player) -> player != me).findFirst().orElseThrow();
		Map<Long, PlayerCard> cards = this.users.getPlayers(List.of(userId, opponent.getUserId()));
		Map<Long, List<SentCode>> codes = this.code.findSentCode(List.of(me.getId(), opponent.getId()))
			.stream()
			.collect(Collectors.groupingBy(SentCode::participantId));
		QuestionLabel question = this.questions.getLabels(List.of(battle.getQuestionId())).getFirst();
		return new BattleReplay(id, battle.getMatchType(), battle.getDifficulty(), question.slug(), question.title(),
				battle.getStartsAt(), battle.getEndedAt(), battle.getDeadlineAt(), result.getOutcomeFor(userId),
				result.getEndReason(),
				side(battle, me, cards.get(userId), codes.getOrDefault(me.getId(), List.of())),
				side(battle, opponent, cards.get(opponent.getUserId()),
						codes.getOrDefault(opponent.getId(), List.of())));
	}

	private Side side(Battle battle, BattleParticipant player, PlayerCard card, List<SentCode> codes) {
		List<Integer> points = this.referee.findPointsAt(battle, player,
				codes.stream().map(SentCode::receivedAt).toList());
		return new Side(card.username(), card.displayName(), card.avatarKey(), player.getScore().total(),
				IntStream.range(0, codes.size()).mapToObj((i) -> toCode(codes.get(i), points.get(i))).toList());
	}

	private static Code toCode(SentCode code, int points) {
		return new Code(code.receivedAt(), code.status(), code.testsPassed(), code.testsTotal(), code.runtimeMs(),
				points, code.sourceCode());
	}

}
