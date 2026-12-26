package com.coderoyale.gamification.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.domain.Score;
import com.coderoyale.scoring.domain.Standing;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The table in docs/04-scoring.md. */
class BattleXpTest {

	private static final Standing SOLVED = new Standing(new Score(800, 60, 80), Instant.EPOCH, 0);

	private static final Standing SOME_TESTS = new Standing(new Score(53, 0, 0), null, 1);

	private static final Standing NO_TEST = new Standing(Score.NOTHING, null, 1);

	@ParameterizedTest(name = "{0}, {1}, {2}: {3}")
	@CsvSource({ "WIN, SOLVED, EASY, 100", "WIN, SOLVED, MEDIUM, 150", "WIN, SOLVED, HARD, 200",
			"WIN, SOME_TESTS, EASY, 100", "WIN, NO_TEST, EASY, 100", "DRAW, SOLVED, EASY, 60",
			"DRAW, SOME_TESTS, MEDIUM, 90", "DRAW, NO_TEST, HARD, 0", "LOSS, SOLVED, EASY, 60",
			"LOSS, SOLVED, HARD, 120", "LOSS, SOME_TESTS, EASY, 25", "LOSS, SOME_TESTS, MEDIUM, 37",
			"LOSS, SOME_TESTS, HARD, 50", "LOSS, NO_TEST, HARD, 0" })
	void rewards(Outcome outcome, String reached, Difficulty difficulty, int xp) {
		Standing standing = switch (reached) {
			case "SOLVED" -> SOLVED;
			case "SOME_TESTS" -> SOME_TESTS;
			default -> NO_TEST;
		};

		assertThat(BattleXp.of(difficulty, outcome, standing)).isEqualTo(xp);
	}

}
