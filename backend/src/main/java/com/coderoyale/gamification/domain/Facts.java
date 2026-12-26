package com.coderoyale.gamification.domain;

/**
 * Everything that achievements can depend on. XP and levels are not in it, because achievements
 * give XP themselves.
 *
 * @param solved different questions that the player has solved, in practice or in battles
 * @param solvedHard the hard ones among them
 * @param topics how many different topics they belong to
 * @param battles battles that count, whatever their result
 * @param bestStreak the most days in a row with a solved question
 * @param solvedAfterManyMistakes whether the player has just solved a question that was difficult for them
 * @param wonWithoutMistake whether the player has just won with nothing but correct code
 * @param beatStrongerPlayer whether the player has just won against a much higher rating
 */
public record Facts(int solved, int solvedHard, int topics, int battles, int wins, int bestStreak, int rating,
		boolean solvedAfterManyMistakes, boolean wonWithoutMistake, boolean beatStrongerPlayer) {
}
