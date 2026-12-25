package com.coderoyale.evaluation.service;

import java.time.Duration;

/** Runs code that nobody trusts, isolated from this server. It knows nothing about right answers. */
public interface CodeExecutor {

	/** @throws SandboxUnavailableException if the sandbox fails, which is never the player's fault */
	Execution execute(Program program);

	boolean isReady();

	/**
	 * @param source a file with the class Solution
	 * @param input what the runner in the sandbox reads, see infra/judge0/runner/Runner.java
	 * @param cpuLimit for all tests together
	 */
	record Program(String source, String input, Duration cpuLimit) {

		/** Short, because the input contains hidden tests. */
		@Override
		public String toString() {
			return "Program";
		}

	}

	/**
	 * @param output one line per finished test, or what the compiler said
	 * @param cpuMillis empty if the code did not compile
	 */
	record Execution(Outcome outcome, String output, Integer cpuMillis, Integer memoryKb) {

		@Override
		public String toString() {
			return "Execution[" + this.outcome + "]";
		}

	}

	/** ENDED says nothing about success: the program may have crashed in the middle. */
	enum Outcome {

		ENDED, COMPILE_ERROR, TIME_LIMIT

	}

}
