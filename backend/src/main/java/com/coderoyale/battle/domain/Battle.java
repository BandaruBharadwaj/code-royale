package com.coderoyale.battle.domain;

import java.time.Instant;
import java.util.UUID;

import com.coderoyale.question.domain.Difficulty;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "battles")
public class Battle {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Enumerated(EnumType.STRING)
	private BattleMode mode;

	@Enumerated(EnumType.STRING)
	private MatchType matchType;

	@Enumerated(EnumType.STRING)
	private BattleStatus status;

	@Enumerated(EnumType.STRING)
	private Difficulty difficulty;

	/** Chosen once both players are known, so that neither has seen the question. */
	private Long questionId;

	private String inviteCode;

	private Instant createdAt;

	/** The end of the lobby or the ready check. Empty as soon as the battle is certain. */
	private Instant expiresAt;

	private Instant startsAt;

	private Instant deadlineAt;

	/** How long our own solution needs. Remembered here, so that it stays the same for the whole battle. */
	private Integer referenceTimeMs;

	/** From then on, the player who is behind can no longer win. Empty if that is not before the deadline. */
	private Instant clinchedAt;

	/** When playing stopped. After that, the last code may still be checked. */
	private Instant endedAt;

	private Instant completedAt;

	/** The battle after which the same two players meet again. Empty for most battles. */
	private UUID rematchOf;

	/** Goes up with every change that players can see. */
	private int revision;

	protected Battle() {
	}

	private Battle(MatchType matchType, BattleStatus status, Difficulty difficulty, String inviteCode,
			Instant createdAt, Instant expiresAt) {
		this.mode = BattleMode.ONE_VS_ONE;
		this.matchType = matchType;
		this.status = status;
		this.difficulty = difficulty;
		this.inviteCode = inviteCode;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
	}

	/** Opens a lobby that waits for a friend. */
	public static Battle againstFriend(Difficulty difficulty, String inviteCode, Instant createdAt,
			Instant expiresAt) {
		return new Battle(MatchType.FRIEND, BattleStatus.LOBBY, difficulty, inviteCode, createdAt, expiresAt);
	}

	/** Opens a lobby that waits for the opponent of an earlier battle. */
	public static Battle rematchOf(Battle before, String inviteCode, Instant createdAt, Instant expiresAt) {
		Battle battle = againstFriend(before.difficulty, inviteCode, createdAt, expiresAt);
		battle.rematchOf = before.id;
		return battle;
	}

	/** Both players are known already, so the ready check starts at once. */
	public static Battle againstRandomPlayer(Difficulty difficulty, Instant createdAt, Instant expiresAt) {
		return new Battle(MatchType.RANDOM, BattleStatus.READY_CHECK, difficulty, null, createdAt, expiresAt);
	}

	/** The computer is always ready, so the player only has to be asked once. */
	public static Battle againstComputer(Difficulty difficulty, Instant createdAt, Instant expiresAt) {
		return new Battle(MatchType.COMPUTER, BattleStatus.READY_CHECK, difficulty, null, createdAt, expiresAt);
	}

	/** The friend has arrived. */
	public void startReadyCheck(Instant expiresAt) {
		changeStatus(BattleStatus.LOBBY, BattleStatus.READY_CHECK);
		this.expiresAt = expiresAt;
	}

	/** Both players are ready. */
	public void startCountdown(Long questionId, Instant startsAt, Instant deadlineAt) {
		changeStatus(BattleStatus.READY_CHECK, BattleStatus.COUNTDOWN);
		this.questionId = questionId;
		this.startsAt = startsAt;
		this.deadlineAt = deadlineAt;
		this.expiresAt = null;
	}

	public void cancel() {
		this.status = BattleStatus.CANCELLED;
		this.expiresAt = null;
		touch();
	}

	/**
	 * From now on, the players know the question.
	 * @param referenceTimeMs how long our own solution needs. Empty if nobody has measured it
	 */
	public void start(Integer referenceTimeMs) {
		changeStatus(BattleStatus.COUNTDOWN, BattleStatus.IN_PROGRESS);
		this.referenceTimeMs = referenceTimeMs;
	}

	/** Has to be called after every verdict. The deadline means that the battle does not end early. */
	public void planEnd(Instant end) {
		this.clinchedAt = end.isBefore(this.deadlineAt) ? end : null;
	}

	/** When the battle ends if nothing else happens. */
	public Instant getPlannedEnd() {
		return (this.clinchedAt != null) ? this.clinchedAt : this.deadlineAt;
	}

	/** Nobody can send code any more. Code that arrived before still counts. */
	public void stop(Instant endedAt) {
		changeStatus(BattleStatus.IN_PROGRESS, BattleStatus.EVALUATING);
		this.endedAt = endedAt;
	}

	/** All code is judged. */
	public void complete(Instant completedAt) {
		changeStatus(BattleStatus.EVALUATING, BattleStatus.COMPLETED);
		this.completedAt = completedAt;
	}

	/** The sandbox failed for too long, so nobody can say who was better. */
	public void declareVoid() {
		changeStatus(BattleStatus.EVALUATING, BattleStatus.VOID);
	}

	private void changeStatus(BattleStatus from, BattleStatus to) {
		if (this.status != from) {
			throw new IllegalStateException(this.status + " cannot become " + to);
		}
		this.status = to;
		touch();
	}

	/** Has to be called for changes outside of this object, for example a new verdict. */
	public void touch() {
		this.revision++;
	}

	/** Before the start, nobody may learn anything about the question. */
	public boolean hasStarted() {
		return switch (this.status) {
			case LOBBY, READY_CHECK, COUNTDOWN, CANCELLED -> false;
			case IN_PROGRESS, EVALUATING, COMPLETED, VOID -> true;
		};
	}

	/** A lobby or a ready check that nobody has finished in time. */
	public boolean isExpiredAt(Instant time) {
		return this.expiresAt != null && !time.isBefore(this.expiresAt);
	}

	public UUID getId() {
		return this.id;
	}

	public BattleMode getMode() {
		return this.mode;
	}

	public MatchType getMatchType() {
		return this.matchType;
	}

	public BattleStatus getStatus() {
		return this.status;
	}

	public Difficulty getDifficulty() {
		return this.difficulty;
	}

	public Long getQuestionId() {
		return this.questionId;
	}

	public String getInviteCode() {
		return this.inviteCode;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

	public Instant getExpiresAt() {
		return this.expiresAt;
	}

	public Instant getStartsAt() {
		return this.startsAt;
	}

	public Instant getDeadlineAt() {
		return this.deadlineAt;
	}

	public Integer getReferenceTimeMs() {
		return this.referenceTimeMs;
	}

	public Instant getClinchedAt() {
		return this.clinchedAt;
	}

	public Instant getEndedAt() {
		return this.endedAt;
	}

	public Instant getCompletedAt() {
		return this.completedAt;
	}

	public UUID getRematchOf() {
		return this.rematchOf;
	}

	public int getRevision() {
		return this.revision;
	}

}
