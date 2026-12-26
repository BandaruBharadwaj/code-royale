package com.coderoyale.gamification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Every achievement of the table in docs/04-scoring.md. */
class AchievementTest {

	@ParameterizedTest(name = "{0} needs {2} {1} and is worth {3} XP")
	@CsvSource({ "FIRST_SOLVE, solved, 1, 25", "SOLVED_5, solved, 5, 50", "SOLVED_10, solved, 10, 150",
			"ALL_ROUNDER, topics, 5, 100", "FIRST_HARD, solvedHard, 1, 100", "STREAK_3, bestStreak, 3, 50",
			"STREAK_7, bestStreak, 7, 150", "STREAK_30, bestStreak, 30, 500", "FIRST_BATTLE, battles, 1, 25",
			"FIRST_WIN, wins, 1, 50", "WINS_10, wins, 10, 200", "WINS_50, wins, 50, 500",
			"RATING_1200, rating, 1200, 200" })
	void goals(Achievement achievement, String number, int goal, int xp) {
		assertThat(achievement.isReachedBy(only(number, goal))).isTrue();
		assertThat(achievement.isReachedBy(only(number, goal + 1))).as("more is fine too").isTrue();
		assertThat(achievement.isReachedBy(only(number, goal - 1))).isFalse();
		assertThat(achievement.getProgress(only(number, goal - 1))).isEqualTo(goal - 1);
		assertThat(achievement.getProgress(only(number, goal + 7))).isEqualTo(goal);
		assertThat(achievement.getGoal()).isEqualTo(goal);
		assertThat(achievement.getXp()).isEqualTo(xp);
	}

	@ParameterizedTest(name = "{0} needs {1} and is worth {2} XP")
	@CsvSource({ "PERSISTENT, solvedAfterManyMistakes, 75", "CLEAN_WIN, wonWithoutMistake, 100",
			"GIANT_SLAYER, beatStrongerPlayer, 150" })
	void moments(Achievement achievement, String moment, int xp) {
		assertThat(achievement.isReachedBy(only(moment, 1))).isTrue();
		assertThat(achievement.isReachedBy(only("nothing", 0))).isFalse();
		assertThat(achievement.getGoal()).isOne();
		assertThat(achievement.getXp()).isEqualTo(xp);
		assertThat(Arrays.stream(Achievement.values()).filter((one) -> one.isReachedBy(only(moment, 1))))
			.containsExactly(achievement);
	}

	@Test
	void everyoneHasItsOwnName() {
		assertThat(Achievement.values()).hasSize(16)
			.extracting(Achievement::getTitle)
			.doesNotHaveDuplicates()
			.allSatisfy((title) -> assertThat(title).isNotBlank());
		assertThat(Achievement.values()).extracting(Achievement::getDescription).doesNotHaveDuplicates();
	}

	/** Everything is 0, except for one number. */
	private static Facts only(String name, int value) {
		return new Facts(name.equals("solved") ? value : 0, name.equals("solvedHard") ? value : 0,
				name.equals("topics") ? value : 0, name.equals("battles") ? value : 0,
				name.equals("wins") ? value : 0, name.equals("bestStreak") ? value : 0,
				name.equals("rating") ? value : 0, name.equals("solvedAfterManyMistakes"),
				name.equals("wonWithoutMistake"), name.equals("beatStrongerPlayer"));
	}

}
