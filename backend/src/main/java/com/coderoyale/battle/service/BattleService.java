package com.coderoyale.battle.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.domain.MatchType;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.battle.repository.BattleParticipantRepository;
import com.coderoyale.battle.repository.BattleRepository;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.notification.domain.NotificationType;
import com.coderoyale.notification.service.NotificationService;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.service.QuestionLabel;
import com.coderoyale.question.service.QuestionService;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Brings two players to the start of a battle. What happens then is in BattleRoom. Every change first locks the battle in the
 * database, so two clicks at the same moment are handled one after the other.
 */
@Service
public class BattleService {

	/** Time to send the link to a friend. */
	private static final Duration LOBBY = Duration.ofMinutes(10);

	/** Friends know each other, and one of them may still be in the chat where the link was sent. */
	private static final Duration READY_CHECK_WITH_FRIEND = Duration.ofMinutes(5);

	private static final Duration READY_CHECK = Duration.ofSeconds(15);

	/** Long enough that both browsers know about the start in time. */
	private static final Duration COUNTDOWN = Duration.ofSeconds(5);

	private final BattleRepository battles;

	private final BattleParticipantRepository participants;

	private final QuestionService questions;

	private final QuestionChooser chooser;

	private final ComputerPlayer computer;

	private final BattleViews views;

	private final NotificationService notifications;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	BattleService(BattleRepository battles, BattleParticipantRepository participants, QuestionService questions,
			QuestionChooser chooser, ComputerPlayer computer, BattleViews views,
			NotificationService notifications, ApplicationEventPublisher events, Clock clock) {
		this.battles = battles;
		this.participants = participants;
		this.questions = questions;
		this.chooser = chooser;
		this.computer = computer;
		this.views = views;
		this.notifications = notifications;
		this.events = events;
		this.clock = clock;
	}

	/** Opens a lobby that waits for a friend. */
	@Transactional
	public BattleView openLobby(Long userId, Difficulty difficulty) {
		requireQuestion(difficulty);
		Instant now = this.clock.instant();
		return open(Battle.againstFriend(difficulty, InviteCodes.create(), now, now.plus(LOBBY)), userId);
	}

	private BattleView open(Battle lobby, Long userId) {
		Battle battle = this.battles.save(lobby);
		return this.views.of(battle, List.of(join(battle, userId)), userId);
	}

	/**
	 * Lets the players of a battle that is over meet again. The first one opens a lobby and the
	 * second one joins it. The lock on the old battle makes sure that they do not open two. The
	 * computer needs no lobby.
	 */
	@Transactional
	public BattleView rematch(Long userId, UUID id) {
		Battle before = this.battles.findForChange(id).orElseThrow(BattleViews::notFound);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		BattleViews.find(players, userId);
		if (before.getStatus() != BattleStatus.COMPLETED && before.getStatus() != BattleStatus.VOID) {
			throw new ApiException(HttpStatus.CONFLICT, "This battle is not over yet.");
		}
		if (before.getMatchType() == MatchType.COMPUTER) {
			return startAgainstComputer(userId, players.getLast().getUserId(), before.getDifficulty());
		}
		Instant now = this.clock.instant();
		Optional<Battle> open = this.battles.findRematch(id).filter((battle) -> !battle.isExpiredAt(now));
		if (open.isPresent()) {
			return joinLobby(userId, open.get().getInviteCode());
		}
		requireQuestion(before.getDifficulty());
		BattleView lobby = open(Battle.rematchOf(before, InviteCodes.create(), now, now.plus(LOBBY)), userId);
		before.touch();
		changed(before);
		players.stream()
			.filter((player) -> !player.getUserId().equals(userId))
			.forEach((opponent) -> this.notifications.send(opponent.getUserId(), NotificationType.REMATCH,
					id.toString(), new RematchNews(id, lobby.you().displayName())));
		return lobby;
	}

	/** Joining again changes nothing and shows the battle. */
	@Transactional
	public BattleView joinLobby(Long userId, String inviteCode) {
		Battle battle = this.battles.findIdByInviteCode(inviteCode)
			.flatMap(this.battles::findForChange)
			.orElseThrow(BattleService::noLobby);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(battle.getId());
		if (players.stream().noneMatch((player) -> player.getUserId().equals(userId))) {
			requireOpen(battle);
			BattleParticipant friend = join(battle, userId);
			battle.startReadyCheck(this.clock.instant().plus(READY_CHECK_WITH_FRIEND));
			players = List.of(players.getFirst(), friend);
			changed(battle);
			closeRematchOffer(battle);
		}
		return this.views.of(battle, players, userId);
	}

	/** What somebody sees who has the link and has not joined yet. */
	@Transactional(readOnly = true)
	public Challenge getChallenge(Long userId, String inviteCode) {
		Battle battle = this.battles.findIdByInviteCode(inviteCode)
			.flatMap(this.battles::findById)
			.orElseThrow(BattleService::noLobby);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(battle.getId());
		boolean joined = players.stream().anyMatch((player) -> player.getUserId().equals(userId));
		if (!joined) {
			requireOpen(battle);
		}
		return new Challenge(joined ? battle.getId() : null, battle.getDifficulty(), battle.getExpiresAt(),
				this.clock.instant(), this.views.ofPlayer(players.getFirst()));
	}

	private void requireOpen(Battle battle) {
		if (battle.getStatus() == BattleStatus.CANCELLED || battle.isExpiredAt(this.clock.instant())) {
			throw noLobby();
		}
		if (battle.getStatus() != BattleStatus.LOBBY) {
			throw new ApiException(HttpStatus.CONFLICT, "Somebody else has already joined this challenge.");
		}
	}

	private static ApiException noLobby() {
		return new ApiException(HttpStatus.NOT_FOUND, "This challenge is not open. Ask your friend for a new link.");
	}

	/** Two strangers were matched and now have to show that they are there. */
	@Transactional
	public void startRandomBattle(Difficulty difficulty, Long player, Long opponent) {
		Instant now = this.clock.instant();
		Battle battle = this.battles.save(Battle.againstRandomPlayer(difficulty, now, now.plus(READY_CHECK)));
		// Always in the same order, so that two such requests cannot wait for each other for ever
		join(battle, Math.min(player, opponent));
		join(battle, Math.max(player, opponent));
	}

	/** The countdown starts at once. In these battles, the player always comes first. */
	@Transactional
	public BattleView startAgainstComputer(Long userId, Long computerId, Difficulty difficulty) {
		List<Long> choice = this.questions.getLabels(requireQuestion(difficulty))
			.stream()
			.filter((question) -> this.computer.knows(question.slug()))
			.map(QuestionLabel::id)
			.toList();
		if (choice.isEmpty()) {
			throw new ApiException(HttpStatus.CONFLICT, "The computer knows no question of this difficulty.");
		}
		Instant now = this.clock.instant();
		Battle battle = this.battles.save(Battle.againstComputer(difficulty, now, now.plus(READY_CHECK)));
		BattleParticipant player = join(battle, userId);
		player.pressReady();
		List<BattleParticipant> players = List.of(player,
				this.participants.saveAndFlush(BattleParticipant.computer(battle, computerId)));
		// The computer has met every question many times, so only the player matters
		startCountdown(battle, choice, List.of(userId));
		return this.views.of(battle, players, userId);
	}

	/**
	 * Asking first whether a player is free would not be enough: somebody could join two lobbies at
	 * the same moment. The database decides, and this only explains its answer.
	 */
	private BattleParticipant join(Battle battle, Long userId) {
		try {
			return this.participants.saveAndFlush(new BattleParticipant(battle, userId));
		}
		catch (DataIntegrityViolationException ex) {
			if (String.valueOf(ex.getMostSpecificCause().getMessage())
				.contains("battle_participants_one_battle_at_a_time")) {
				throw new AlreadyInBattleException();
			}
			throw ex;
		}
	}

	@Transactional(readOnly = true)
	public Optional<UUID> findCurrentId(Long userId) {
		return this.participants.findActiveBattle(userId).map(Battle::getId);
	}

	/** The lobby or battle that a player is in, for example after reloading the page. */
	@Transactional(readOnly = true)
	public Optional<BattleView> findCurrent(Long userId) {
		return this.participants.findActiveBattle(userId)
			.map((battle) -> this.views.of(battle, this.participants.findByBattleIdOrderById(battle.getId()), userId));
	}

	/** The second player who is ready starts the countdown. */
	@Transactional
	public BattleView ready(Long userId, UUID id) {
		Battle battle = this.battles.findForChange(id).orElseThrow(BattleViews::notFound);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		BattleParticipant me = BattleViews.find(players, userId);
		if (battle.getStatus() == BattleStatus.COUNTDOWN) {
			return this.views.of(battle, players, userId);
		}
		if (battle.getStatus() != BattleStatus.READY_CHECK || battle.isExpiredAt(this.clock.instant())) {
			throw new ApiException(HttpStatus.CONFLICT, "This battle is not waiting for you.");
		}
		me.pressReady();
		battle.touch();
		if (players.stream().allMatch((player) -> player.getState() == ParticipantState.READY)) {
			startCountdown(battle, requireQuestion(battle.getDifficulty()),
					players.stream().map(BattleParticipant::getUserId).toList());
		}
		changed(battle);
		return this.views.of(battle, players, userId);
	}

	private void startCountdown(Battle battle, List<Long> choice, List<Long> userIds) {
		Long question = this.chooser.choose(choice, userIds);
		Duration battleTime = this.questions.keepForBattle(question);
		Instant start = this.clock.instant().plus(COUNTDOWN);
		battle.startCountdown(question, start, start.plus(battleTime));
	}

	/** Leaving a lobby or a ready check closes it for both. */
	@Transactional
	public BattleView leave(Long userId, UUID id) {
		Battle battle = this.battles.findForChange(id).orElseThrow(BattleViews::notFound);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		BattleParticipant me = BattleViews.find(players, userId);
		if (battle.getStatus() == BattleStatus.CANCELLED) {
			return this.views.of(battle, players, userId);
		}
		if (battle.getStatus() != BattleStatus.LOBBY && battle.getStatus() != BattleStatus.READY_CHECK) {
			throw new ApiException(HttpStatus.CONFLICT, "This battle has already started.");
		}
		me.leave();
		cancel(battle, players, players.stream().filter((player) -> player != me).toList());
		return this.views.of(battle, players, userId);
	}

	@Transactional(readOnly = true)
	List<UUID> findExpired() {
		return this.battles.findExpired(this.clock.instant());
	}

	/** Closes a lobby or a ready check whose time is over, unless somebody was faster and changed it. */
	@Transactional
	void closeIfExpired(UUID id) {
		this.battles.findForChange(id)
			.filter((battle) -> battle.isExpiredAt(this.clock.instant()))
			.ifPresent((battle) -> {
				List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
				cancel(battle, players,
						players.stream().filter((player) -> player.getState() == ParticipantState.READY).toList());
			});
	}

	private void cancel(Battle battle, List<BattleParticipant> players, List<BattleParticipant> stillInterested) {
		battle.cancel();
		players.forEach(BattleParticipant::release);
		// Before the events, because a listener may want to match the players again at once
		this.battles.flush();
		changed(battle);
		closeRematchOffer(battle);
		if (battle.getMatchType() == MatchType.RANDOM && !stillInterested.isEmpty()) {
			this.events.publishEvent(
					new ReadyCheckFailedEvent(stillInterested.stream().map(BattleParticipant::getUserId).toList()));
		}
	}

	/** Nothing may invite to a lobby that is closed or full. */
	private void closeRematchOffer(Battle lobby) {
		if (lobby.getRematchOf() != null) {
			this.notifications.withdraw(NotificationType.REMATCH, lobby.getRematchOf().toString());
			this.events.publishEvent(new BattleChangedEvent(lobby.getRematchOf()));
		}
	}

	private void changed(Battle battle) {
		this.events.publishEvent(new BattleChangedEvent(battle.getId()));
	}

	/** Refuses a battle that could never start. */
	public List<Long> requireQuestion(Difficulty difficulty) {
		List<Long> choice = this.questions.findPublishedIds(difficulty);
		if (choice.isEmpty()) {
			throw new ApiException(HttpStatus.CONFLICT, "There is no question of this difficulty yet.");
		}
		return choice;
	}

}
