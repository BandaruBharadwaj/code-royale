package com.coderoyale.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import com.coderoyale.scoring.domain.JudgedCode;
import com.coderoyale.scoring.domain.Score;
import com.coderoyale.scoring.domain.Standing;
import com.coderoyale.scoring.service.ScoreRules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules and the examples of docs/04-scoring.md: 20 minutes, 3 public and 7 hidden tests. */
class ScoreRulesTest {

	private static final Instant START = Instant.parse("2026-12-26T10:00:00Z");

	private static final Instant DEADLINE = START.plus(Duration.ofMinutes(20));

	private static final ScoreRules RULES = new ScoreRules(START, DEADLINE, 100);

	private static JudgedCode code(String time, int publicPassed, int hiddenPassed, Integer cpuMillis) {
		return new JudgedCode(at(time), publicPassed, 3, hiddenPassed, 7, cpuMillis);
	}

	private static Instant at(String minutesAndSeconds) {
		String[] parts = minutesAndSeconds.split(":");
		return START.plusSeconds(60L * Integer.parseInt(parts[0]) + Integer.parseInt(parts[1]));
	}

	// ---- Points

	@Test
	void ashaSolvesItAfterOneWrongSubmission() {
		Standing asha = RULES.rate(List.of(code("4:40", 3, 3, 100), code("8:00", 3, 7, 100)));

		assertThat(asha.score()).isEqualTo(new Score(800, 62, 80));
		assertThat(asha.score().total()).isEqualTo(942);
		assertThat(asha.solvedAt()).isEqualTo(at("8:00"));
		assertThat(asha.wrongCodes()).isOne();
	}

	@Test
	void benSolvesItLaterWithSlowerCode() {
		assertThat(RULES.rate(List.of(code("9:00", 3, 7, 300))).score()).isEqualTo(new Score(800, 66, 50))
			.returns(916, Score::total);
	}

	@Test
	void chenIsFastButWrong() {
		Standing chen = RULES.rate(List.of(code("2:00", 3, 5, 1)));

		assertThat(chen.score()).isEqualTo(new Score(617, 0, 0));
		assertThat(chen.hasSolved()).isFalse();
	}

	@Test
	void whoeverSendsNothingHasNothing() {
		assertThat(RULES.rate(List.of())).isEqualTo(new Standing(Score.NOTHING, null, 0));
	}

	/** Speed can never make up for a failed test. */
	@Test
	void everyCorrectSolutionBeatsEveryWrongOne() {
		Standing slowest = RULES.rate(List.of(code("0:01", 0, 0, 1), code("19:59", 3, 7, 100_000)));

		assertThat(slowest.score()).isEqualTo(new Score(800, 0, 0));
		for (int publicPassed = 0; publicPassed <= 3; publicPassed++) {
			for (int hiddenPassed = 0; hiddenPassed <= 7; hiddenPassed++) {
				if (publicPassed + hiddenPassed < 10) {
					Standing fast = RULES.rate(List.of(code("0:00", publicPassed, hiddenPassed, 1)));
					assertThat(slowest.isBetterThan(fast)).isTrue();
					assertThat(fast.isBetterThan(slowest)).isFalse();
				}
			}
		}
	}

	@ParameterizedTest(name = "{0} public and {1} hidden tests: {2}")
	@CsvSource({ "0, 0, 0", "1, 0, 53", "2, 0, 106", "3, 0, 160", "0, 1, 91", "0, 7, 640", "3, 6, 708", "3, 7, 800" })
	void hiddenTestsAreWorthMore(int publicPassed, int hiddenPassed, int points) {
		assertThat(RULES.rate(List.of(code("5:00", publicPassed, hiddenPassed, 100))).score().correctness())
			.isEqualTo(points);
	}

	@ParameterizedTest(name = "at {0} after {1} wrong submissions: {2}")
	@CsvSource({ "0:00, 0, 120", "0:01, 0, 119", "0:10, 0, 119", "0:11, 0, 118", "10:00, 0, 60", "19:50, 0, 1",
			"19:51, 0, 0", "10:00, 5, 10", "10:00, 6, 0", "10:00, 7, 0" })
	void timeBonusShrinks(String time, int wrongBefore, int points) {
		List<JudgedCode> codes = new ArrayList<>();
		for (int i = 0; i < wrongBefore; i++) {
			codes.add(new JudgedCode(START, 0, 3, i % 7, 7, 100));
		}
		codes.add(code(time, 3, 7, 100));

		assertThat(RULES.rate(codes).score().time()).isEqualTo(points);
	}

	@ParameterizedTest(name = "{0} ms compared with 100 ms: {1}")
	@CsvSource({ "1, 80", "100, 80", "200, 80", "201, 50", "400, 50", "401, 20", "800, 20", "801, 0", "2000000000, 0",
			", 80" })
	void efficiencyBonusHasSteps(Integer cpuMillis, int points) {
		assertThat(RULES.rate(List.of(code("5:00", 3, 7, cpuMillis))).score().efficiency()).isEqualTo(points);
	}

	@Test
	void withoutAReferenceNobodyLosesPoints() {
		ScoreRules unmeasured = new ScoreRules(START, DEADLINE, null);

		assertThat(unmeasured.rate(List.of(code("5:00", 3, 7, 9_000))).score().efficiency()).isEqualTo(80);
	}

	// ---- Which code counts

	@Test
	void bestCodeCountsAndNotTheLast() {
		Standing player = RULES.rate(List.of(code("1:00", 3, 5, 100), code("2:00", 3, 1, 100), code("3:00", 0, 0, null)));

		assertThat(player.score().correctness()).isEqualTo(617);
		assertThat(player.wrongCodes()).isEqualTo(3);
	}

	@Test
	void orderOfTheListDoesNotMatter() {
		JudgedCode wrong = code("4:40", 3, 3, 100);
		JudgedCode right = code("8:00", 3, 7, 100);

		assertThat(RULES.rate(List.of(right, wrong))).isEqualTo(RULES.rate(List.of(wrong, right)));
	}

	@Test
	void laterMistakesDoNotTakePointsAway() {
		assertThat(RULES.rate(List.of(code("8:00", 3, 7, 100), code("9:00", 0, 0, 100))).score().total()).isEqualTo(952);
	}

	/** Possible if the first solution waited for a broken sandbox. */
	@Test
	void earlierOfTwoEqualSolutionsCounts() {
		Standing player = RULES.rate(List.of(code("8:02", 3, 7, 100), code("8:01", 3, 7, 100)));

		assertThat(player.solvedAt()).isEqualTo(at("8:01"));
	}

	// ---- The winner

	@Test
	void morePointsWin() {
		Standing asha = RULES.rate(List.of(code("4:40", 3, 3, 100), code("8:00", 3, 7, 100)));
		Standing ben = RULES.rate(List.of(code("9:00", 3, 7, 300)));

		assertThat(asha.isBetterThan(ben)).isTrue();
		assertThat(ben.isBetterThan(asha)).isFalse();
	}

	@Test
	void ofTwoEqualSolutionsTheFirstWins() {
		Standing first = RULES.rate(List.of(code("8:01", 3, 7, 100)));
		Standing second = RULES.rate(List.of(code("8:02", 3, 7, 100)));

		assertThat(first.score()).isEqualTo(second.score());
		assertThat(first.isBetterThan(second)).isTrue();
		assertThat(second.isBetterThan(first)).isFalse();
	}

	@Test
	void equalPointsWithoutASolutionAreADraw() {
		Standing first = RULES.rate(List.of(code("1:00", 3, 5, 100)));
		Standing second = RULES.rate(List.of(code("2:00", 3, 5, 100)));

		assertThat(first.isBetterThan(second)).isFalse();
		assertThat(second.isBetterThan(first)).isFalse();
	}

	@Test
	void solutionsOfTheSameMomentAreADraw() {
		Standing both = RULES.rate(List.of(code("8:00", 3, 7, 100)));

		assertThat(both.isBetterThan(both)).isFalse();
	}

	// ---- The early end

	@Test
	void ashasLeadIsSafeJustAfterNineThirty() {
		Score asha = new Score(800, 62, 80);

		assertThat(RULES.lastChanceAgainst(asha, 0)).isEqualTo(at("9:30").plus(1, ChronoUnit.MICROS));
	}

	@Test
	void perfectSolutionIsSafeAtOnce() {
		for (int second = 0; second < 1_200; second++) {
			Instant now = START.plusSeconds(second);
			Score perfect = RULES.rate(List.of(new JudgedCode(now, 3, 3, 7, 7, 100))).score();

			assertThat(RULES.lastChanceAgainst(perfect, 0)).isBeforeOrEqualTo(now);
		}
	}

	/** On the start page, Ben has two wrong submissions and could only reach 932. */
	@Test
	void wrongSubmissionsOfTheOpponentMakeALeadSafer() {
		Score asha = new Score(800, 62, 80);

		assertThat(RULES.lastChanceAgainst(asha, 1)).isBefore(at("8:00"));
		assertThat(RULES.lastChanceAgainst(asha, 2)).isBefore(RULES.lastChanceAgainst(asha, 1));
		assertThat(RULES.lastChanceAgainst(asha, 20)).isEqualTo(START);
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 1, 5, 20 })
	void slowSolutionCanBeOvertakenUntilTheDeadline(int wrongCodes) {
		assertThat(RULES.lastChanceAgainst(new Score(800, 29, 50), wrongCodes)).isEqualTo(DEADLINE);
	}

	/**
	 * Compares the calculated moment with what perfect code would really get: a moment before it is
	 * too late, that is more than the leader has, and then never again.
	 */
	@ParameterizedTest(name = "a battle of {0} seconds")
	@ValueSource(longs = { 60, 600, 1_200, 2_700, 1_001 })
	void lastChanceIsExact(long seconds) {
		ScoreRules rules = new ScoreRules(START, START.plusSeconds(seconds), 100);
		for (int total = 880; total <= 1_000; total++) {
			for (int wrongCodes = 0; wrongCodes <= 13; wrongCodes++) {
				Instant tooLate = rules.lastChanceAgainst(new Score(800, total - 880, 80), wrongCodes);
				if (tooLate.isBefore(rules.deadlineAt())) {
					assertThat(perfectCode(rules, tooLate, wrongCodes)).isLessThanOrEqualTo(total);
				}
				if (tooLate.isAfter(START)) {
					assertThat(perfectCode(rules, tooLate.minus(1, ChronoUnit.MICROS), wrongCodes)).isGreaterThan(total);
				}
			}
		}
	}

	private static int perfectCode(ScoreRules rules, Instant time, int wrongCodes) {
		List<JudgedCode> codes = new ArrayList<>();
		for (int i = 0; i < wrongCodes; i++) {
			codes.add(new JudgedCode(START.minusSeconds(1), 0, 3, 0, 7, 1));
		}
		codes.add(new JudgedCode(time, 3, 3, 7, 7, 1));
		return rules.rate(codes).score().total();
	}

}
