package com.coderoyale.live;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/** Sends news to the browsers of one player, if they are listening. */
@Service
public class LiveMessages {

	static final String BATTLES = "/queue/battles";

	static final String NOTIFICATIONS = "/queue/notifications";

	private final SimpMessagingTemplate messages;

	private final LiveConnections connections;

	LiveMessages(SimpMessagingTemplate messages, LiveConnections connections) {
		this.messages = messages;
		this.connections = connections;
	}

	/** Saves the work for players who are not connected. */
	public boolean isConnected(Long userId) {
		return this.connections.isConnected(userId.toString());
	}

	/** Never put anything into this that the player may not know. */
	public void sendBattle(Long userId, Object battle) {
		this.messages.convertAndSendToUser(userId.toString(), BATTLES, battle);
	}

	public void sendNotifications(Long userId, Object notifications) {
		this.messages.convertAndSendToUser(userId.toString(), NOTIFICATIONS, notifications);
	}

}
