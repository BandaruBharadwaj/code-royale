package com.coderoyale.evaluation.service;

/** The sandbox did not answer or failed by itself. The player's code was not judged. */
public class SandboxUnavailableException extends RuntimeException {

	public SandboxUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

}
