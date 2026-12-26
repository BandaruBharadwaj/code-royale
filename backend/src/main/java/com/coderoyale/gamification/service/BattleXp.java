package com.coderoyale.gamification.service;

import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.domain.Standing;

/** How much XP a battle is worth. The table is in docs/04-scoring.md. */
final class BattleXp {

	private static final int WIN = 100;

	private static final int DRAW = 60;

	/** Solving the question is worth something even if the opponent was better. */
	private static final int LOST_BUT_SOLVED = 60;

	private static final int LOST_WITH_SOME_TESTS = 25;

	private BattleXp() {
	}

	static int of(Difficulty difficulty, Outcome outcome, Standing standing) {
		boolean nothingWorked = standing.score().total() == 0;
		int xp = switch (outcome) {
			case WIN -> WIN;
			case DRAW -> nothingWorked ? 0 : DRAW;
			case LOSS -> nothingWorked ? 0 : (standing.hasSolved() ? LOST_BUT_SOLVED : LOST_WITH_SOME_TESTS);
		};
		return multiply(xp, difficulty);
	}

	/** Difficult questions are worth more, in battles and in practice. */
	static int multiply(int xp, Difficulty difficulty) {
		return switch (difficulty) {
			case EASY -> xp;
			case MEDIUM -> xp * 3 / 2;
			case HARD -> xp * 2;
		};
	}

}
