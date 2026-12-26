package com.coderoyale.user.domain;

import java.util.Optional;

/** Titles for XP. XP never goes down, so nobody loses a title. The table is in docs/04-scoring.md. */
public enum Rank {

	ROOKIE_CODER(0), APPRENTICE(1_000), HACKER(5_000), CODE_MASTER(15_000), LEGEND(40_000);

	private final int startsAt;

	Rank(int startsAt) {
		this.startsAt = startsAt;
	}

	public static Rank at(int xp) {
		Rank rank = ROOKIE_CODER;
		while (rank.next().isPresent() && rank.next().get().startsAt <= xp) {
			rank = rank.next().get();
		}
		return rank;
	}

	/** Empty for the highest one. */
	public Optional<Rank> next() {
		return (ordinal() + 1 < values().length) ? Optional.of(values()[ordinal() + 1]) : Optional.empty();
	}

	public int getStartsAt() {
		return this.startsAt;
	}

}
