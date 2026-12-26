package com.coderoyale.leaderboard.service;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

import com.coderoyale.user.domain.Rank;

/**
 * A ranking.
 *
 * @param season empty unless it is the ranking of a month
 * @param players the best ones
 * @param you your own line, also if you are among the best. Empty if you have no points yet
 */
public record LeaderboardView(Board board, Season season, List<Line> players, Line you) {

	/**
	 * @param endsAt when the next month begins
	 * @param isOver whether nothing can change any more
	 * @param previous empty for the first month
	 * @param next empty for the current month
	 */
	public record Season(YearMonth month, Instant endsAt, boolean isOver, YearMonth previous, YearMonth next) {
	}

	/** @param points XP or rating, depending on the ranking */
	public record Line(long place, String username, String displayName, String avatarKey, int level, Rank rank,
			long points) {
	}

}
