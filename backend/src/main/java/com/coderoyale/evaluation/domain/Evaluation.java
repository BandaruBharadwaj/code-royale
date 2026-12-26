package com.coderoyale.evaluation.domain;

import java.util.Collections;
import java.util.List;

/**
 * The result of running one solution.
 *
 * @param compilerMessage only for COMPILE_ERROR
 * @param tests in the order of the question's tests
 * @param cpuMillis measured by the sandbox for the whole program, including the start of Java
 */
public record Evaluation(Verdict verdict, String compilerMessage, List<TestOutcome> tests, Integer cpuMillis,
		Integer memoryKb) {

	public static Evaluation of(List<TestOutcome> tests, Integer cpuMillis, Integer memoryKb) {
		TestVerdict firstFailed = tests.stream()
			.map(TestOutcome::verdict)
			.filter((verdict) -> verdict != TestVerdict.PASSED)
			.findFirst()
			.orElse(TestVerdict.PASSED);
		return new Evaluation(Verdict.of(firstFailed), null, tests, cpuMillis, memoryKb);
	}

	public static Evaluation compileError(String message, int numberOfTests) {
		List<TestOutcome> tests = Collections.nCopies(numberOfTests, TestOutcome.of(TestVerdict.NOT_RUN));
		return new Evaluation(Verdict.COMPILE_ERROR, message, tests, null, null);
	}

	/** The same result with another measurement. */
	public Evaluation withCpuMillis(Integer cpuMillis) {
		return new Evaluation(this.verdict, this.compilerMessage, this.tests, cpuMillis, this.memoryKb);
	}

	public int passedTests() {
		return (int) this.tests.stream().filter(TestOutcome::passed).count();
	}

}
