package com.coderoyale.battle.service;

import java.util.UUID;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Closes lobbies and ready checks when their time is over, and starts and ends battles. All times
 * are in the database, so a restart of the server forgets nothing.
 */
@Component
public class BattleTimer {

	private static final Logger logger = LoggerFactory.getLogger(BattleTimer.class);

	private final BattleService battles;

	private final BattleRoom room;

	BattleTimer(BattleService battles, BattleRoom room) {
		this.battles = battles;
		this.room = room;
	}

	@Scheduled(fixedDelayString = "${code-royale.battles.check-every}",
			initialDelayString = "${code-royale.battles.check-every}")
	public void check() {
		this.battles.findExpired().forEach((battle) -> tryTo(this.battles::closeIfExpired, battle));
		this.room.findDue().forEach((battle) -> tryTo(this.room::update, battle));
		this.room.findComputersTurn().forEach((battle) -> tryTo(this.room::playForComputer, battle));
	}

	private static void tryTo(Consumer<UUID> change, UUID battle) {
		try {
			change.accept(battle);
		}
		catch (RuntimeException ex) {
			// The next round tries again. Other battles must not wait for this one.
			logger.error("Could not change battle {} in time", battle, ex);
		}
	}

}
