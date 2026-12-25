package com.coderoyale.submission.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Not only spaces, and no control characters, because PostgreSQL cannot store all of them. */
record CodeRequest(@NotNull(message = CODE_RULE) @Pattern(
		regexp = "(?s)(?=.*\\S)[\\n\\r\\t\\f[^\\p{Cc}\\p{Cs}]]{1,50000}", message = CODE_RULE) String sourceCode) {

	private static final String CODE_RULE = "Send 1 to 50,000 characters of code";

}
