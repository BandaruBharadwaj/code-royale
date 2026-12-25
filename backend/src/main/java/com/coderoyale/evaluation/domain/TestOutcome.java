package com.coderoyale.evaluation.domain;

/**
 * What happened in one test. The three texts come from the player's program, which may have read
 * every test. Show them to a player only if no hidden test was part of the same run.
 *
 * @param answer what the method returned, as JSON
 * @param printed what the program printed
 * @param error for example "ArithmeticException: / by zero (line 7)"
 * @param millis measured by the program itself, so good enough to show but not to score
 */
public record TestOutcome(TestVerdict verdict, String answer, String printed, String error, Integer millis) {

	public static TestOutcome of(TestVerdict verdict) {
		return new TestOutcome(verdict, null, null, null, null);
	}

	public boolean passed() {
		return this.verdict == TestVerdict.PASSED;
	}

}
