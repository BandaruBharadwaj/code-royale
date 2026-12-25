package com.coderoyale.user.api;

import jakarta.validation.constraints.Pattern;

/** Fields that are missing stay unchanged. */
record UpdateProfileRequest(
		@Pattern(regexp = "(?=.*[\\p{L}\\p{N}])" + TEXT + "{1,40}",
				message = "Use 1 to 40 characters with at least one letter or digit") String displayName,
		@Pattern(regexp = "(?:\\n|" + TEXT + "){0,300}", message = "Use at most 300 characters") String bio,
		String avatarKey) {

	/**
	 * One visible character. Control characters are refused, and so are the invisible signs
	 * that reverse the reading direction, because they can fake another player's name.
	 */
	private static final String TEXT = "[^\\p{Cc}\\p{Cs}\\x{202A}-\\x{202E}\\x{2066}-\\x{2069}]";

}
