package com.coderoyale.gamification.domain;

import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Something special that a player can reach once. The names are saved, so never rename one. New
 * ones can be added at any time: players who deserve them get them with their next reward.
 */
public enum Achievement {

	FIRST_SOLVE("First light", "Solve your first question", 1, 25, Facts::solved),

	SOLVED_5("Warmed up", "Solve 5 different questions", 5, 50, Facts::solved),

	SOLVED_10("Problem solver", "Solve 10 different questions", 10, 150, Facts::solved),

	ALL_ROUNDER("All-rounder", "Solve questions from 5 different topics", 5, 100, Facts::topics),

	FIRST_HARD("No fear", "Solve a hard question", 1, 100, Facts::solvedHard),

	PERSISTENT("Never give up", "Solve a question after 5 or more wrong submissions for it", 75,
			Facts::solvedAfterManyMistakes),

	STREAK_3("Good habit", "Solve a question on 3 days in a row", 3, 50, Facts::bestStreak),

	STREAK_7("One full week", "Solve a question on 7 days in a row", 7, 150, Facts::bestStreak),

	STREAK_30("Unstoppable", "Solve a question on 30 days in a row", 30, 500, Facts::bestStreak),

	FIRST_BATTLE("Into the arena", "Finish a battle against another player", 1, 25, Facts::battles),

	FIRST_WIN("First victory", "Win a battle against another player", 1, 50, Facts::wins),

	WINS_10("Contender", "Win 10 battles", 10, 200, Facts::wins),

	WINS_50("Champion", "Win 50 battles", 50, 500, Facts::wins),

	CLEAN_WIN("Flawless", "Beat another player by solving the question at the first try", 100, Facts::wonWithoutMistake),

	GIANT_SLAYER("Giant slayer", "Beat somebody whose rating is at least 100 points higher", 150,
			Facts::beatStrongerPlayer),

	RATING_1200("Rising star", "Reach a rating of 1200", 1200, 200, Facts::rating);

	private final String title;

	private final String description;

	private final int goal;

	private final int xp;

	private final ToIntFunction<Facts> progress;

	Achievement(String title, String description, int goal, int xp, ToIntFunction<Facts> progress) {
		this.title = title;
		this.description = description;
		this.goal = goal;
		this.xp = xp;
		this.progress = progress;
	}

	/** For something that happens in one moment, so there is no progress to show. */
	Achievement(String title, String description, int xp, Predicate<Facts> happened) {
		this(title, description, 1, xp, (facts) -> happened.test(facts) ? 1 : 0);
	}

	public boolean isReachedBy(Facts facts) {
		return getProgress(facts) == this.goal;
	}

	/** Never more than the goal. */
	public int getProgress(Facts facts) {
		return Math.min(this.goal, this.progress.applyAsInt(facts));
	}

	public String getTitle() {
		return this.title;
	}

	public String getDescription() {
		return this.description;
	}

	public int getGoal() {
		return this.goal;
	}

	public int getXp() {
		return this.xp;
	}

}
