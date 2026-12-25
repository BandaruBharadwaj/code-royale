package com.coderoyale.battle.service;

import java.security.SecureRandom;
import java.util.stream.Collectors;

/** Secret enough that nobody finds the lobby of a stranger by guessing: 31^10 possibilities. */
final class InviteCodes {

	/** Without 0, 1, I, L and O, which look alike. */
	private static final String LETTERS = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";

	private static final int LENGTH = 10;

	private static final SecureRandom RANDOM = new SecureRandom();

	private InviteCodes() {
	}

	static String create() {
		return RANDOM.ints(LENGTH, 0, LETTERS.length())
			.mapToObj((i) -> LETTERS.substring(i, i + 1))
			.collect(Collectors.joining());
	}

}
