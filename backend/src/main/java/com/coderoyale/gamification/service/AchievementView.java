package com.coderoyale.gamification.service;

import java.time.Instant;

import com.coderoyale.gamification.domain.Achievement;

/**
 * An achievement as a player sees it.
 *
 * @param progress how much of the goal is reached
 * @param unlockedAt empty as long as the player does not have it
 */
public record AchievementView(Achievement code, String title, String description, int goal, int progress, int xp,
		Instant unlockedAt) {

	static AchievementView of(Achievement achievement, int progress, Instant unlockedAt) {
		return new AchievementView(achievement, achievement.getTitle(), achievement.getDescription(),
				achievement.getGoal(), progress, achievement.getXp(), unlockedAt);
	}

}
