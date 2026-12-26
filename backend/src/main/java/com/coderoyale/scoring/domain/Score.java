package com.coderoyale.scoring.domain;

/** The points of one player in one battle. The bonuses are 0 unless every test passes. */
public record Score(int correctness, int time, int efficiency) {

	public static final Score NOTHING = new Score(0, 0, 0);

	public int total() {
		return this.correctness + this.time + this.efficiency;
	}

}
