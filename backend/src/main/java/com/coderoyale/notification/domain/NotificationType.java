package com.coderoyale.notification.domain;

/** What a notification is about. The website has a text for each of them. */
public enum NotificationType {

	/** XP, achievements, a new level or a new rank. */
	REWARD,

	/** The opponent of an earlier battle waits in a new lobby. It disappears when the lobby is closed. */
	REMATCH

}
