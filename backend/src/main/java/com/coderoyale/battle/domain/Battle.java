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

	private Instant startsAt;

	private Instant deadlineAt;

	private Instant completedAt;

	protected Battle() {
	}

	private Battle(MatchType matchType, BattleStatus status, Difficulty difficulty, String inviteCode,
			Instant createdAt) {
		this.mode = BattleMode.ONE_VS_ONE;
		this.matchType = matchType;
		this.status = status;
		this.difficulty = difficulty;
		this.inviteCode = inviteCode;
		this.createdAt = createdAt;
	}

	/** Opens a lobby that waits for a friend. */
	public static Battle againstFriend(Difficulty difficulty, String inviteCode, Instant createdAt) {
		return new Battle(MatchType.FRIEND, BattleStatus.LOBBY, difficulty, inviteCode, createdAt);
	}

	/** Both players are known already, so the ready check starts at once. */
	public static Battle againstRandomPlayer(Difficulty difficulty, Instant createdAt) {
		return new Battle(MatchType.RANDOM, BattleStatus.READY_CHECK, difficulty, null, createdAt);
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

	public Instant getStartsAt() {
		return this.startsAt;
	}

	public Instant getDeadlineAt() {
		return this.deadlineAt;
	}

	public Instant getCompletedAt() {
		return this.completedAt;
	}

}
