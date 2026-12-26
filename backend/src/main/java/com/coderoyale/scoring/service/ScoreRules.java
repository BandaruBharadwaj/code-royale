package com.coderoyale.scoring.service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

import com.coderoyale.scoring.domain.JudgedCode;
import com.coderoyale.scoring.domain.Score;
import com.coderoyale.scoring.domain.Standing;

/**
 * The points of a battle, as docs/04-scoring.md explains them. This only calculates: it knows no
 * database and no clock, so tests can check every rule.
 *
 * @param referenceMillis how long our own solution works. Empty if nobody has measured it
 */
public record ScoreRules(Instant startsAt, Instant deadlineAt, Integer referenceMillis) {

	private static final int PUBLIC_TESTS = 160;

	private static final int HIDDEN_TESTS = 640;

	private static final int TIME = 120;

	private static final int PER_WRONG_CODE = 10;

	/** The best code counts. If two are equally good, the earlier one counts. */
	public Standing rate(List<JudgedCode> codes) {
		Score best = Score.NOTHING;
		Instant solvedAt = null;
		int wrongCodes = 0;
		for (JudgedCode code : codes.stream().sorted(Comparator.comparing(JudgedCode::receivedAt)).toList()) {
			Score score = rate(code, wrongCodes);
			if (score.total() > best.total()) {
				best = score;
				solvedAt = code.isCorrect() ? code.receivedAt() : null;
			}
			if (!code.isCorrect()) {
				wrongCodes++;
			}
		}
		return new Standing(best, solvedAt, wrongCodes);
	}

	private Score rate(JudgedCode code, int wrongBefore) {
		int correctness = share(PUBLIC_TESTS, code.publicPassed(), code.publicTests())
				+ share(HIDDEN_TESTS, code.hiddenPassed(), code.hiddenTests());
		if (!code.isCorrect()) {
			return new Score(correctness, 0, 0);
		}
		return new Score(correctness, timeBonus(code.receivedAt(), wrongBefore),
				Efficiency.points(code.cpuMillis(), this.referenceMillis));
	}

	private static int share(int points, int passed, int tests) {
		return points * passed / tests;
	}

	private int timeBonus(Instant receivedAt, int wrongBefore) {
		long left = micros(receivedAt, this.deadlineAt);
		long bonus = TIME * left / micros(this.startsAt, this.deadlineAt);
		return Math.toIntExact(Math.max(0, bonus - PER_WRONG_CODE * wrongBefore));
	}

	/**
	 * When it is too late to overtake a player who has solved the question: from this moment on,
	 * even perfect code gets no more points. The deadline, if that never happens before.
	 * @param wrongCodes of the player who is behind
	 */
	public Instant lastChanceAgainst(Score leader, int wrongCodes) {
		int lead = leader.total() - PUBLIC_TESTS - HIDDEN_TESTS - Efficiency.MOST_POINTS;
		if (lead < 0) {
			return this.deadlineAt;
		}
		// The time bonus still reaches the first number of points that is too much for the leader
		// as long as this share of the time is left
		long tooMuch = lead + PER_WRONG_CODE * wrongCodes + 1L;
		if (tooMuch > TIME) {
			return this.startsAt;
		}
		long leftForThat = Math.ceilDiv(tooMuch * micros(this.startsAt, this.deadlineAt), TIME);
		return this.deadlineAt.minus(leftForThat - 1, ChronoUnit.MICROS);
	}

	private static long micros(Instant from, Instant to) {
		return Duration.between(from, to).toNanos() / 1000;
	}

}
