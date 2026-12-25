package com.coderoyale.auth.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

record RegisterRequest(@ValidEmail String email,
		@NotNull(message = USERNAME_RULE) @Pattern(regexp = "[A-Za-z0-9_]{3,20}",
				message = USERNAME_RULE) String username,
		@ValidPassword String password) {

	private static final String USERNAME_RULE = "Use 3 to 20 letters, digits or underscores";

	/** Keeps the password out of log files. */
	@Override
	public String toString() {
		return "RegisterRequest";
	}

}
