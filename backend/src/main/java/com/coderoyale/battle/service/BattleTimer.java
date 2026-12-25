package com.coderoyale.battle.service;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Closes lobbies and ready checks when their time is over. All times are in the database, so a
 * restart of the server forgets nothing.
 */
@Component
public class BattleTimer {

	private static final Logger logger = LoggerFactory.getLogger(BattleTimer.class);

	private final BattleService battles;

	BattleTimer(BattleService battles) {
		this.battles = battles;
	}

	@Scheduled(fixedDelayString = "${code-royale.battles.check-every}",
			initialDelayString = "${code-royale.battles.check-every}")
	public void check() {
		for (UUID battle : this.battles.findDue()) {
			try {
				this.battles.closeIfDue(battle);
			}
			catch (RuntimeException ex) {
				// The next round tries again. Other battles must not wait for this one.
				logger.error("Could not close battle {}", battle, ex);
			}
		}
	}

}
