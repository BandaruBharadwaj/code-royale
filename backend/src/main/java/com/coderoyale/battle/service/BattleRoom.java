package com.coderoyale.battle.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.battle.repository.BattleParticipantRepository;
import com.coderoyale.battle.repository.BattleRepository;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.submission.service.Attempt;
import com.coderoyale.submission.service.BattleCodeJudgedEvent;
import com.coderoyale.submission.service.BattleCodeService;
import com.coderoyale.submission.service.RunView;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A battle from its start to its end. Only the server's clock decides. Every method first locks
 * the battle in the database and then lets it start or end if it is time for that, so nobody has
 * to wait for the timer and nobody can be too late without being noticed. It looks at the clock
 * only once, otherwise the time could run out between two of its steps.
 */
@Service
public class BattleRoom {

	/** The sandbox gets this much time for the last code. After that, nobody knows who was better. */
	private static final Duration JUDGING = Duration.ofMinutes(3);

	private final BattleRepository battles;

	private final BattleParticipantRepository participants;

	private final BattleCodeService code;

	private final QuestionJudgingService questions;

	private final BattleReferee referee;

	private final ComputerPlayer computer;

	private final BattleViews views;

	private final TransactionTemplate transaction;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	BattleRoom(BattleRepository battles, BattleParticipantRepository participants, BattleCodeService code,
			QuestionJudgingService questions, BattleReferee referee, ComputerPlayer computer, BattleViews views,
			TransactionTemplate transaction, ApplicationEventPublisher events, Clock clock) {
		this.battles = battles;
		this.participants = participants;
		this.code = code;
		this.questions = questions;
		this.referee = referee;
		this.computer = computer;
		this.views = views;
		this.transaction = transaction;
		this.events = events;
		this.clock = clock;
	}

	/** Everything the player needs to continue, for example after the connection was lost. */
	@Transactional
	public BattleView get(Long userId, UUID id) {
		Room room = enter(userId, id);
		return this.views.of(room.battle(), room.players(), userId);
	}

	/** Nothing is locked while the program runs. */
	public RunView run(Long userId, UUID id, String sourceCode) {
		Long question = this.transaction.execute((status) -> {
			Room room = enter(userId, id);
			requireRunning(room.battle());
			return room.battle().getQuestionId();
		});
		return this.code.run(userId, question, sourceCode);
	}

	@Transactional
	public BattleView submit(Long userId, UUID id, String idempotencyKey, String sourceCode) {
		Room room = enter(userId, id);
		if (!this.code.isKnownRequest(userId, idempotencyKey)) {
			requireRunning(room.battle());
			send(room, room.find(userId), idempotencyKey, sourceCode);
		}
		return this.views.of(room.battle(), room.players(), userId);
	}

	private void send(Room room, BattleParticipant player, String idempotencyKey, String sourceCode) {
		this.code.submit(player.getUserId(), room.battle().getQuestionId(), player.getId(), idempotencyKey, sourceCode,
				room.now());
		room.battle().touch();
		changed(room.battle());
	}

	/** The battles in which the computer has to do something now. */
	@Transactional(readOnly = true)
	List<UUID> findComputersTurn() {
		Instant now = this.clock.instant();
		List<BattleParticipant> seats = this.participants.findComputerAtWork();
		Map<Long, List<Attempt>> sent = this.code.findAttempts(seats.stream().map(BattleParticipant::getId).toList())
			.stream()
			.collect(Collectors.groupingBy(Attempt::participantId));
		return seats.stream()
			.filter((seat) -> findMove(seat.getBattle(), sent.getOrDefault(seat.getId(), List.of()), now).isPresent())
			.map((seat) -> seat.getBattle().getId())
			.toList();
	}

	/** Sends the next program of the computer, if nothing has changed in the meantime. */
	@Transactional
	void playForComputer(UUID id) {
		Room room = lock(id);
		update(room);
		if (room.battle().getStatus() != BattleStatus.IN_PROGRESS) {
			return;
		}
		BattleParticipant seat = room.players().getLast();
		List<Attempt> sent = this.code.findAttempts(List.of(seat.getId()));
		findMove(room.battle(), sent, room.now()).ifPresent((move) -> {
			String slug = this.questions.get(room.battle().getQuestionId()).slug();
			send(room, seat, id + " " + sent.size(), this.computer.getProgram(slug, move));
		});
	}

	private Optional<ComputerPlayer.Move> findMove(Battle battle, List<Attempt> sent, Instant now) {
		Instant nextAt = this.code.limitsAfter(sent).nextAt();
		return (nextAt != null && now.isBefore(nextAt)) ? Optional.empty()
				: this.computer.findMove(battle, sent, now);
	}

	/** Surrendering twice changes nothing. */
	@Transactional
	public BattleView surrender(Long userId, UUID id) {
		Room room = enter(userId, id);
		if (room.find(userId).getState() != ParticipantState.SURRENDERED) {
			requireRunning(room.battle());
			room.find(userId).surrender();
			room.battle().stop(room.now());
			update(room);
			changed(room.battle());
		}
		return this.views.of(room.battle(), room.players(), userId);
	}

	private static void requireRunning(Battle battle) {
		if (battle.getStatus() == BattleStatus.IN_PROGRESS) {
			return;
		}
		throw new ApiException(HttpStatus.CONFLICT,
				(battle.hasStarted() || battle.getStatus() == BattleStatus.CANCELLED) ? "This battle is over."
						: "This battle has not started yet.");
	}

	/** Runs in the thread that has judged the code. */
	@EventListener
	void judged(BattleCodeJudgedEvent event) {
		this.transaction.executeWithoutResult((status) -> {
			UUID id = this.participants.findBattleId(event.participantId()).orElseThrow();
			Room room = lock(id);
			update(room);
			room.battle().touch();
			if (room.battle().getStatus() == BattleStatus.IN_PROGRESS) {
				room.battle().planEnd(this.referee.findEnd(room.battle(), room.players(), room.now()));
				update(room);
			}
			changed(room.battle());
		});
	}

	@Transactional(readOnly = true)
	List<UUID> findDue() {
		return this.battles.findDue(this.clock.instant());
	}

	/** Starts or ends a battle if it is time for that. */
	@Transactional
	void update(UUID id) {
		update(lock(id));
	}

	private Room enter(Long userId, UUID id) {
		Room room = lock(id);
		room.find(userId);
		update(room);
		return room;
	}

	private Room lock(UUID id) {
		Battle battle = this.battles.findForChange(id).orElseThrow(BattleViews::notFound);
		return new Room(battle, this.participants.findByBattleIdOrderById(id), this.clock.instant());
	}

	private void update(Room room) {
		Battle battle = room.battle();
		int before = battle.getRevision();
		Instant now = room.now();
		if (battle.getStatus() == BattleStatus.COUNTDOWN && !now.isBefore(battle.getDeadlineAt())) {
			// The server was off for the whole battle
			battle.cancel();
			room.release();
		}
		if (battle.getStatus() == BattleStatus.COUNTDOWN && !now.isBefore(battle.getStartsAt())) {
			battle.start(this.questions.findReferenceMillis(battle.getQuestionId()).orElse(null));
		}
		if (battle.getStatus() == BattleStatus.IN_PROGRESS && !now.isBefore(battle.getPlannedEnd())) {
			battle.stop(battle.getPlannedEnd());
		}
		if (battle.getStatus() == BattleStatus.EVALUATING) {
			finishIfJudged(room);
		}
		if (battle.getRevision() != before) {
			changed(battle);
		}
	}

	private void finishIfJudged(Room room) {
		boolean judged = this.code.isJudged(room.playerIds());
		if (!judged && room.now().isBefore(room.battle().getEndedAt().plus(JUDGING))) {
			return;
		}
		boolean unknown = !judged && this.code.giveUp(room.playerIds());
		if (!unknown || room.hasSurrender()) {
			this.referee.decide(room.battle(), room.players(), room.now());
			room.battle().complete(room.now());
		}
		else {
			room.battle().declareVoid();
		}
		room.release();
	}

	private void changed(Battle battle) {
		this.events.publishEvent(new BattleChangedEvent(battle.getId()));
	}

	/** A locked battle with its players, and the moment that counts for everything that happens now. */
	private record Room(Battle battle, List<BattleParticipant> players, Instant now) {

		BattleParticipant find(Long userId) {
			return BattleViews.find(this.players, userId);
		}

		List<Long> playerIds() {
			return this.players.stream().map(BattleParticipant::getId).toList();
		}

		boolean hasSurrender() {
			return this.players.stream().anyMatch((player) -> player.getState() == ParticipantState.SURRENDERED);
		}

		void release() {
			this.players.forEach(BattleParticipant::release);
		}

	}

}
