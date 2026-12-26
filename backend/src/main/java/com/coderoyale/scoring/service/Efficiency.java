package com.coderoyale.scoring.service;

/**
 * The bonus for code that needs little computing time, compared with our own solution. The limits
 * are wide on purpose: the same code can need twice as long when the computer is busy, and nobody
 * should lose a battle because of that. docs/04-scoring.md has the measurements behind them.
 */
public final class Efficiency {

	public static final int MOST_POINTS = 80;

	private Efficiency() {
	}

	/** A time that nobody has measured is no reason to lose points, so it may be null. */
	public static int points(Integer cpuMillis, Integer referenceMillis) {
		if (cpuMillis == null || referenceMillis == null || cpuMillis <= 2L * referenceMillis) {
			return MOST_POINTS;
		}
		if (cpuMillis <= 4L * referenceMillis) {
			return 50;
		}
		return (cpuMillis <= 8L * referenceMillis) ? 20 : 0;
	}

}
