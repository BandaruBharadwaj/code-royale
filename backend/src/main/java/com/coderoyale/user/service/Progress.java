package com.coderoyale.user.service;

import com.coderoyale.user.domain.Rank;

/**
 * How far somebody has come with their XP. The rules are in docs/04-scoring.md.
 *
 * @param levelStartsAt the XP with which this level began
 * @param nextRank empty for legends
 */
public record Progress(int xp, int level, int levelStartsAt, int nextLevelAt, Rank rank, Rank nextRank,
		Integer nextRankAt) {

	/** Every level needs this much XP more than the one before. */
	private static final int STEP = 100;

	public static Progress at(int xp) {
		int level = 1;
		while (startOf(level + 1) <= xp) {
			level++;
		}
		Rank rank = Rank.at(xp);
		return new Progress(xp, level, (int) startOf(level), (int) startOf(level + 1), rank, rank.next().orElse(null),
				rank.next().map(Rank::getStartsAt).orElse(null));
	}

	private static long startOf(int level) {
		return STEP * level * (level - 1L) / 2;
	}

}
