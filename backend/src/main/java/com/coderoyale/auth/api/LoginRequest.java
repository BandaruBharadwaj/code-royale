package com.coderoyale.auth.api;

import jakarta.validation.constraints.NotEmpty;

record LoginRequest(@ValidEmail String email, @NotEmpty(message = "Enter your password") String password) {

	/** Keeps the password out of log files. */
	@Override
	public String toString() {
		return "LoginRequest";
	}

}
