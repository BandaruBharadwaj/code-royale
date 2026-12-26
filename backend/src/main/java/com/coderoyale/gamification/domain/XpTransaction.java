package com.coderoyale.gamification.domain;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** XP that a player has earned. The database allows only one line per player and source. */
@Entity
@Table(name = "xp_transactions")
public class XpTransaction {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	private int amount;

	@Enumerated(EnumType.STRING)
	private XpSource sourceType;

	private String sourceId;

	private Instant createdAt;

	protected XpTransaction() {
	}

	/** @param sourceId for example the id of a battle */
	public XpTransaction(Long userId, int amount, XpSource sourceType, String sourceId, Instant createdAt) {
		this.userId = userId;
		this.amount = amount;
		this.sourceType = sourceType;
		this.sourceId = sourceId;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return this.id;
	}

	public Long getUserId() {
		return this.userId;
	}

	public int getAmount() {
		return this.amount;
	}

}
