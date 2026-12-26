package com.coderoyale.submission.domain;

import com.coderoyale.evaluation.domain.Verdict;

/** SYSTEM_ERROR means the sandbox failed, not the player. */
public enum SubmissionStatus {

	QUEUED, RUNNING, ACCEPTED, WRONG_ANSWER, COMPILE_ERROR, RUNTIME_ERROR, TIME_LIMIT, MEMORY_LIMIT, SYSTEM_ERROR;

	public boolean isFinal() {
		return this != QUEUED && this != RUNNING;
	}

	/** Every verdict has a status with the same name. */
	static SubmissionStatus of(Verdict verdict) {
		return valueOf(verdict.name());
	}

}
