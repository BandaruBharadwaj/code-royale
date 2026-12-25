package com.coderoyale.battle.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.domain.MatchType;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.battle.repository.BattleParticipantRepository;
import com.coderoyale.battle.repository.BattleRepository;
import com.coderoyale.battle.service.BattleView.Player;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.service.QuestionService;
import com.coderoyale.user.service.PlayerCard;
import com.coderoyale.user.service.UserService;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Brings two players to the start of a battle. Every change first locks the battle in the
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

	private final UserService users;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	BattleService(BattleRepository battles, BattleParticipantRepository participants, QuestionService questions,
			QuestionChooser chooser, UserService users, ApplicationEventPublisher events, Clock clock) {
		this.battles = battles;
		this.participants = participants;
		this.questions = questions;
		this.chooser = chooser;
		this.users = users;
		this.events = events;
		this.clock = clock;
	}

	/** Opens a lobby that waits for a friend. */
	@Transactional
	public BattleView openLobby(Long userId, Difficulty difficulty) {
		requireQuestion(difficulty);
		Instant now = this.clock.instant();
		Battle battle = this.battles
			.save(Battle.againstFriend(difficulty, InviteCodes.create(), now, now.plus(LOBBY)));
		return view(battle, List.of(join(battle, userId)), userId);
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
		}
		return view(battle, players, userId);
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
		BattleParticipant challenger = players.getFirst();
		PlayerCard card = this.users.getPlayers(List.of(challenger.getUserId())).get(challenger.getUserId());
		return new Challenge(joined ? battle.getId() : null, battle.getDifficulty(), battle.getExpiresAt(),
				this.clock.instant(), Player.of(card, challenger.getState()));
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
			.map((battle) -> view(battle, this.participants.findByBattleIdOrderById(battle.getId()), userId));
	}

	/** Battles of other players look like unknown ones. */
	@Transactional(readOnly = true)
	public BattleView get(Long userId, UUID id) {
		Battle battle = this.battles.findById(id).orElseThrow(BattleService::notFound);
		return view(battle, this.participants.findByBattleIdOrderById(id), userId);
	}

	/** The second player who is ready starts the countdown. */
	@Transactional
	public BattleView ready(Long userId, UUID id) {
		Battle battle = this.battles.findForChange(id).orElseThrow(BattleService::notFound);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		BattleParticipant me = find(players, userId);
		if (battle.getStatus() == BattleStatus.COUNTDOWN) {
			return view(battle, players, userId);
		}
		if (battle.getStatus() != BattleStatus.READY_CHECK || battle.isExpiredAt(this.clock.instant())) {
			throw new ApiException(HttpStatus.CONFLICT, "This battle is not waiting for you.");
		}
		me.pressReady();
		if (players.stream().allMatch((player) -> player.getState() == ParticipantState.READY)) {
			startCountdown(battle, players);
		}
		return view(battle, players, userId);
	}

	private void startCountdown(Battle battle, List<BattleParticipant> players) {
		List<Long> choice = requireQuestion(battle.getDifficulty());
		Long question = this.chooser.choose(choice, players.stream().map(BattleParticipant::getUserId).toList());
		Duration battleTime = this.questions.keepForBattle(question);
		Instant start = this.clock.instant().plus(COUNTDOWN);
		battle.startCountdown(question, start, start.plus(battleTime));
	}

	/** Leaving a lobby or a ready check closes it for both. */
	@Transactional
	public BattleView leave(Long userId, UUID id) {
		Battle battle = this.battles.findForChange(id).orElseThrow(BattleService::notFound);
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		BattleParticipant me = find(players, userId);
		if (battle.getStatus() == BattleStatus.CANCELLED) {
			return view(battle, players, userId);
		}
		if (battle.getStatus() != BattleStatus.LOBBY && battle.getStatus() != BattleStatus.READY_CHECK) {
			throw new ApiException(HttpStatus.CONFLICT, "This battle has already started.");
		}
		me.leave();
		cancel(battle, players, players.stream().filter((player) -> player != me).toList());
		return view(battle, players, userId);
	}

	@Transactional(readOnly = true)
	List<UUID> findDue() {
		return this.battles.findDue(this.clock.instant());
	}

	/** Closes a battle whose time is over, unless somebody was faster and changed it. */
	@Transactional
	void closeIfDue(UUID id) {
		Battle battle = this.battles.findForChange(id).orElse(null);
		Instant now = this.clock.instant();
		if (battle == null) {
			return;
		}
		List<BattleParticipant> players = this.participants.findByBattleIdOrderById(id);
		if (battle.isExpiredAt(now)) {
			cancel(battle, players,
					players.stream().filter((player) -> player.getState() == ParticipantState.READY).toList());
		}
		else if (battle.getStatus() == BattleStatus.COUNTDOWN && !now.isBefore(battle.getStartsAt())) {
			// Until Phase 8 adds the battle itself, it ends where it should begin
			cancel(battle, players, List.of());
		}
	}

	private void cancel(Battle battle, List<BattleParticipant> players, List<BattleParticipant> stillInterested) {
		battle.cancel();
		players.forEach(BattleParticipant::release);
		// Before the event, because a listener may want to match the players again at once
		this.battles.flush();
		if (battle.getMatchType() == MatchType.RANDOM && !stillInterested.isEmpty()) {
			this.events.publishEvent(
					new ReadyCheckFailedEvent(stillInterested.stream().map(BattleParticipant::getUserId).toList()));
		}
	}

	/** Refuses a battle that could never start. */
	public List<Long> requireQuestion(Difficulty difficulty) {
		List<Long> choice = this.questions.findPublishedIds(difficulty);
		if (choice.isEmpty()) {
			throw new ApiException(HttpStatus.CONFLICT, "There is no question of this difficulty yet.");
		}
		return choice;
	}

	private BattleView view(Battle battle, List<BattleParticipant> players, Long userId) {
		BattleParticipant me = find(players, userId);
		Map<Long, PlayerCard> cards = this.users
			.getPlayers(players.stream().map(BattleParticipant::getUserId).toList());
		Player opponent = players.stream()
			.filter((player) -> player != me)
			.findFirst()
			.map((player) -> Player.of(cards.get(player.getUserId()), player.getState()))
			.orElse(null);
		return new BattleView(battle.getId(), battle.getMatchType(), battle.getStatus(), battle.getDifficulty(),
				battle.getInviteCode(), battle.getExpiresAt(), battle.getStartsAt(), this.clock.instant(),
				Player.of(cards.get(userId), me.getState()), opponent);
	}

	private static BattleParticipant find(List<BattleParticipant> players, Long userId) {
		return players.stream()
			.filter((player) -> player.getUserId().equals(userId))
			.findFirst()
			.orElseThrow(BattleService::notFound);
	}

	private static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "There is no battle at this address.");
	}

}
