package com.coderoyale.battle.service;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.coderoyale.live.LiveMessages;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Shows both players at once what has changed. This happens after the change is saved and in its
 * own threads, so a slow connection never holds up a battle.
 */
@Component
class BattleMessages {

	private static final Logger logger = LoggerFactory.getLogger(BattleMessages.class);

	private static final int THREADS = 2;

	private final BattleViews views;

	private final LiveMessages messages;

	/** Several changes in a row need only one message, because it contains the whole battle. */
	private final Set<UUID> waiting = ConcurrentHashMap.newKeySet();

	private final ExecutorService workers = Executors.newFixedThreadPool(THREADS,
			Thread.ofPlatform().name("battle-messages-", 1).factory());

	BattleMessages(BattleViews views, LiveMessages messages) {
		this.views = views;
		this.messages = messages;
	}

	@TransactionalEventListener
	void changed(BattleChangedEvent event) {
		UUID battle = event.battleId();
		if (this.waiting.add(battle)) {
			this.workers.execute(() -> {
				this.waiting.remove(battle);
				try {
					send(battle);
				}
				catch (RuntimeException ex) {
					// The website also asks by itself from time to time
					logger.warn("Could not send the news of battle {}", battle, ex);
				}
			});
		}
	}

	private void send(UUID battle) {
		Map<Long, BattleView> views = this.views.ofAll(battle);
		views.forEach((userId, view) -> {
			if (this.messages.isConnected(userId)) {
				this.messages.sendBattle(userId, view);
			}
		});
	}

	@PreDestroy
	void stop() {
		this.workers.shutdownNow();
	}

}
