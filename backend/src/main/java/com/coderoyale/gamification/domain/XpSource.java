package com.coderoyale.gamification.domain;

/** What a player can earn XP with. Each source can pay only once, and its id says for what. */
public enum XpSource {

	/** A battle that counts. The id is the one of the battle. */
	BATTLE,

	/** The first correct solution of a question in practice. The id is the one of the question. */
	PRACTICE,

	/** The first solved question of a day. The id is the date. */
	DAILY,

	/** The id is the name of the {@link Achievement}. Such a line also means that it is unlocked. */
	ACHIEVEMENT

}
