package com.coderoyale.notification.service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.coderoyale.live.LiveMessages;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Shows news at once. This happens after they are saved and in its own thread, so nobody waits for it. */
@Component
class NotificationMessages {

	private static final Logger logger = LoggerFactory.getLogger(NotificationMessages.class);

	private final NotificationService notifications;

	private final LiveMessages messages;

	/** Several news in a row need only one message, because it contains the whole list. */
	private final Set<Long> waiting = ConcurrentHashMap.newKeySet();

	private final ExecutorService worker = Executors
		.newSingleThreadExecutor(Thread.ofPlatform().name("notifications").factory());

	NotificationMessages(NotificationService notifications, LiveMessages messages) {
		this.notifications = notifications;
		this.messages = messages;
	}

	@TransactionalEventListener
	void changed(NotificationsChangedEvent event) {
		Long userId = event.userId();
		if (this.messages.isConnected(userId) && this.waiting.add(userId)) {
			this.worker.execute(() -> {
				this.waiting.remove(userId);
				try {
					this.messages.sendNotifications(userId, this.notifications.get(userId));
				}
				catch (RuntimeException ex) {
					// The website also asks when it opens a page
					logger.warn("Could not send news to player {}", userId, ex);
				}
			});
		}
	}

	@PreDestroy
	void stop() {
		this.worker.shutdownNow();
	}

}
