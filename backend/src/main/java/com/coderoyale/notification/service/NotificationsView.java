package com.coderoyale.notification.service;

import java.time.Instant;
import java.util.List;

import com.coderoyale.notification.domain.NotificationType;
import tools.jackson.databind.JsonNode;

/**
 * The news of a player. This is always the whole list, so a browser that was offline for a moment
 * misses nothing.
 *
 * @param unread also counts news that are too old for the list
 * @param items the newest first
 * @param serverTime shows which of two answers is newer
 */
public record NotificationsView(int unread, List<Item> items, Instant serverTime) {

	/** @param payload depends on the type, see API_DOCUMENTATION.md */
	public record Item(Long id, NotificationType type, JsonNode payload, Instant createdAt, boolean read) {
	}

}
