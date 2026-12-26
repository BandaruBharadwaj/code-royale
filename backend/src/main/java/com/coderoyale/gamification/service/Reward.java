package com.coderoyale.gamification.service;

import java.util.List;

import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.user.domain.Rank;
import com.coderoyale.user.service.Progress;

/**
 * What a player got for one battle or one solved question.
 *
 * @param xp all lines together
 * @param newLevel empty if the level is still the same
 * @param newRank empty if the rank is still the same
 */
public record Reward(int xp, List<Line> lines, Integer newLevel, Rank newRank) {

	/** @param name of the question or the achievement, otherwise empty */
	public record Line(XpSource source, String name, int xp) {
	}

	static Reward of(List<Line> lines, int xpBefore) {
		int xp = lines.stream().mapToInt(Line::xp).sum();
		Progress before = Progress.at(xpBefore);
		Progress after = Progress.at(xpBefore + xp);
		return new Reward(xp, List.copyOf(lines), (after.level() > before.level()) ? after.level() : null,
				(after.rank() != before.rank()) ? after.rank() : null);
	}

	/** Whether there is something that the result of a battle alone does not explain. */
	boolean isSpecial() {
		return this.newLevel != null || this.newRank != null
				|| this.lines.stream().anyMatch((line) -> line.source() != XpSource.BATTLE);
	}

}
