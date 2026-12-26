package com.coderoyale.battle.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One player in one battle. Score and rating stay empty until the battle is decided. */
@Entity
@Table(name = "battle_participants")
public class BattleParticipant {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "battle_id")
	private Battle battle;

	private Long userId;

	@Enumerated(EnumType.STRING)
	private ParticipantState state;

	/** True until the battle is over. The database allows only one active battle per player. */
	private boolean active;

	private Integer finalScore;

	private Integer correctnessPoints;

	private Integer efficiencyPoints;

	private Integer timePoints;

	private Integer ratingBefore;

	private Integer ratingAfter;

	protected BattleParticipant() {
	}

	public BattleParticipant(Battle battle, Long userId) {
		this.battle = battle;
		this.userId = userId;
		this.state = ParticipantState.JOINED;
		this.active = true;
	}

	public void pressReady() {
		this.state = ParticipantState.READY;
	}

	public void leave() {
		this.state = ParticipantState.LEFT;
	}

	public void surrender() {
		this.state = ParticipantState.SURRENDERED;
	}

	/** Lets the player start another battle, because this one is over. */
	public void release() {
		this.active = false;
	}

	public Long getId() {
		return this.id;
	}

	public Battle getBattle() {
		return this.battle;
	}

	public Long getUserId() {
		return this.userId;
	}

	public ParticipantState getState() {
		return this.state;
	}

	public boolean isActive() {
		return this.active;
	}

	public Integer getFinalScore() {
		return this.finalScore;
	}

}
