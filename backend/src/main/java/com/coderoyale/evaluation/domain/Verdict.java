package com.coderoyale.evaluation.domain;

/** The verdict on a whole solution. ACCEPTED means that every test passed. */
public enum Verdict {

	ACCEPTED, WRONG_ANSWER, COMPILE_ERROR, RUNTIME_ERROR, TIME_LIMIT, MEMORY_LIMIT;

	/** The first test that failed decides. */
	static Verdict of(TestVerdict firstFailed) {
		return switch (firstFailed) {
			case PASSED -> ACCEPTED;
			case WRONG_ANSWER -> WRONG_ANSWER;
			case TIME_LIMIT -> TIME_LIMIT;
			case MEMORY_LIMIT -> MEMORY_LIMIT;
			case RUNTIME_ERROR, NOT_RUN -> RUNTIME_ERROR;
		};
	}

}
