package com.coderoyale.user.domain;

import com.coderoyale.scoring.domain.Outcome;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** What a player has reached. It shares its id with the {@link User}. */
@Entity
@Table(name = "user_statistics")
public class UserStatistics {

	/** Where everybody begins, as in chess. */
	public static final int FIRST_RATING = 1000;

	/** The database allows nothing above. */
	private static final int HIGHEST_RATING = 10_000;

	@Id
	private Long userId;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User user;

	private int rating;

	private int wins;

	private int losses;

	private int draws;

	private int xpTotal;

	protected UserStatistics() {
	}

	public UserStatistics(User user) {
		this.user = user;
		this.rating = FIRST_RATING;
	}

	/** @param ratingChange below 0 if the player loses points */
	public void addBattle(Outcome outcome, int ratingChange) {
		this.rating = Math.clamp(this.rating + ratingChange, 0, HIGHEST_RATING);
		switch (outcome) {
			case WIN -> this.wins++;
			case DRAW -> this.draws++;
			case LOSS -> this.losses++;
		}
	}

	public void addXp(int amount) {
		this.xpTotal += amount;
	}

	public Long getUserId() {
		return this.userId;
	}

	public int getRating() {
		return this.rating;
	}

	public int getWins() {
		return this.wins;
	}

	public int getLosses() {
		return this.losses;
	}

	public int getDraws() {
		return this.draws;
	}

	public int getXpTotal() {
		return this.xpTotal;
	}

}
