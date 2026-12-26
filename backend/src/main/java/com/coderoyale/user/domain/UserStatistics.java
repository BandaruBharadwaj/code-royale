package com.coderoyale.user.domain;

import java.time.LocalDate;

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

	private static final int XP_PER_COIN = 10;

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

	/** Days in a row with a solved question, up to the last one. */
	private int streakDays;

	private int bestStreakDays;

	/** Empty if the player has not solved anything yet. */
	private LocalDate lastSolvedOn;

	private int coinsSpent;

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

	/** Returns false if the day has been counted before. */
	public boolean addSolvedDay(LocalDate day) {
		if (this.lastSolvedOn != null && !day.isAfter(this.lastSolvedOn)) {
			return false;
		}
		this.streakDays = day.minusDays(1).equals(this.lastSolvedOn) ? this.streakDays + 1 : 1;
		this.bestStreakDays = Math.max(this.bestStreakDays, this.streakDays);
		this.lastSolvedOn = day;
		return true;
	}

	/** The streak ends when a whole day has passed without a solved question. */
	public int getStreakOn(LocalDate today) {
		boolean isAlive = this.lastSolvedOn != null && !this.lastSolvedOn.isBefore(today.minusDays(1));
		return isAlive ? this.streakDays : 0;
	}

	public void spend(int coins) {
		this.coinsSpent += coins;
	}

	/** Coins come with XP. Buying something costs coins, but never XP. */
	public int getCoins() {
		return this.xpTotal / XP_PER_COIN - this.coinsSpent;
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

	public int getBestStreakDays() {
		return this.bestStreakDays;
	}

	public LocalDate getLastSolvedOn() {
		return this.lastSolvedOn;
	}

}
