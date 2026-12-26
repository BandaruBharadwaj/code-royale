package com.coderoyale.user.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.coderoyale.user.domain.Rank;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The levels and ranks from docs/04-scoring.md. */
class ProgressTest {

	@ParameterizedTest(name = "{0} XP: level {1}, from {2} to {3}")
	@CsvSource({ "0, 1, 0, 100", "99, 1, 0, 100", "100, 2, 100, 300", "299, 2, 100, 300", "300, 3, 300, 600",
			"600, 4, 600, 1000", "999, 4, 600, 1000", "1000, 5, 1000, 1500", "4500, 10, 4500, 5500",
			"40000, 28, 37800, 40600", "2000000000, 6325, 1999965000, 2000597500" })
	void levels(int xp, int level, int start, int next) {
		Progress progress = Progress.at(xp);

		assertThat(progress.xp()).isEqualTo(xp);
		assertThat(progress.level()).isEqualTo(level);
		assertThat(progress.levelStartsAt()).isEqualTo(start);
		assertThat(progress.nextLevelAt()).isEqualTo(next);
	}

	@ParameterizedTest(name = "{0} XP: {1}, then {2} at {3}")
	@CsvSource({ "0, ROOKIE_CODER, APPRENTICE, 1000", "999, ROOKIE_CODER, APPRENTICE, 1000",
			"1000, APPRENTICE, HACKER, 5000", "4999, APPRENTICE, HACKER, 5000", "5000, HACKER, CODE_MASTER, 15000",
			"14999, HACKER, CODE_MASTER, 15000", "15000, CODE_MASTER, LEGEND, 40000",
			"39999, CODE_MASTER, LEGEND, 40000", "40000, LEGEND, , ", "2000000000, LEGEND, , " })
	void ranks(int xp, Rank rank, Rank next, Integer nextAt) {
		Progress progress = Progress.at(xp);

		assertThat(progress.rank()).isEqualTo(rank);
		assertThat(progress.nextRank()).isEqualTo(next);
		assertThat(progress.nextRankAt()).isEqualTo(nextAt);
	}

}
