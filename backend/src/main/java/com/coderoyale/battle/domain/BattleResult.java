package com.coderoyale.battle.domain;

import java.time.Instant;

import com.coderoyale.scoring.domain.Outcome;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** How a battle ended. The database allows only one per battle. */
@Entity
@Table(name = "battle_results")
public class BattleResult {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "battle_id")
	private Battle battle;

	private Long winnerUserId;

	@Enumerated(EnumType.STRING)
	private BattleOutcome outcome;

	@Enumerated(EnumType.STRING)
	private EndReason endReason;

	private Instant decidedAt;

	protected BattleResult() {
	}

	private BattleResult(Battle battle, BattleOutcome outcome, Long winnerUserId, EndReason endReason,
			Instant decidedAt) {
		this.battle = battle;
		this.outcome = outcome;
		this.winnerUserId = winnerUserId;
		this.endReason = endReason;
		this.decidedAt = decidedAt;
	}

	public static BattleResult wonBy(Long userId, Battle battle, EndReason endReason, Instant decidedAt) {
		return new BattleResult(battle, BattleOutcome.WIN, userId, endReason, decidedAt);
	}

	public static BattleResult draw(Battle battle, EndReason endReason, Instant decidedAt) {
		return new BattleResult(battle, BattleOutcome.DRAW, null, endReason, decidedAt);
	}

	public Outcome getOutcomeFor(Long userId) {
		if (this.outcome == BattleOutcome.DRAW) {
			return Outcome.DRAW;
		}
		return this.winnerUserId.equals(userId) ? Outcome.WIN : Outcome.LOSS;
	}

	public Long getId() {
		return this.id;
	}

	public Battle getBattle() {
		return this.battle;
	}

	/** Empty after a draw. */
	public Long getWinnerUserId() {
		return this.winnerUserId;
	}

	public BattleOutcome getOutcome() {
		return this.outcome;
	}

	public EndReason getEndReason() {
		return this.endReason;
	}

	public Instant getDecidedAt() {
		return this.decidedAt;
	}

}
