package com.coderoyale.submission.domain;

/** SYSTEM_ERROR means the sandbox failed, not the player. */
public enum SubmissionStatus {

	QUEUED, RUNNING, ACCEPTED, WRONG_ANSWER, COMPILE_ERROR, RUNTIME_ERROR, TIME_LIMIT, MEMORY_LIMIT, SYSTEM_ERROR

}
