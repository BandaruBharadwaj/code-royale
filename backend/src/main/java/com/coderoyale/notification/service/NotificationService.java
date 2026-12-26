package com.coderoyale.notification.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.coderoyale.notification.domain.Notification;
import com.coderoyale.notification.domain.NotificationType;
import com.coderoyale.notification.repository.NotificationRepository;
import com.coderoyale.notification.service.NotificationsView.Item;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** News for players. They are saved, so they also reach players who are not here at the moment. */
@Service
public class NotificationService {

	private static final int LIST = 30;

	private static final Duration KEEP = Duration.ofDays(30);

	private final NotificationRepository notifications;

	private final JsonMapper json;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	NotificationService(NotificationRepository notifications, JsonMapper json, ApplicationEventPublisher events,
			Clock clock) {
		this.notifications = notifications;
		this.json = json;
		this.events = events;
		this.clock = clock;
	}

	/**
	 * Is saved together with what the news are about. News about the same source replace the
	 * earlier ones, so nobody can fill somebody's list by repeating something.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void send(Long userId, NotificationType type, String sourceId, Object payload) {
		Instant now = this.clock.instant();
		this.notifications.deleteOlder(userId, now.minus(KEEP));
		this.notifications.delete(type, sourceId, List.of(userId));
		this.notifications.save(new Notification(userId, type, sourceId, this.json.writeValueAsString(payload), now));
		this.events.publishEvent(new NotificationsChangedEvent(userId));
	}

	/** Takes back news that are no longer true, for all players who got them. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void withdraw(NotificationType type, String sourceId) {
		List<Long> players = this.notifications.findUserIds(type, sourceId);
		if (!players.isEmpty()) {
			this.notifications.delete(type, sourceId, players);
			players.forEach((userId) -> this.events.publishEvent(new NotificationsChangedEvent(userId)));
		}
	}

	@Transactional(readOnly = true)
	public NotificationsView get(Long userId) {
		// Before reading, so that an answer never looks newer than it is
		Instant now = this.clock.instant();
		List<Item> items = this.notifications.findByUserIdOrderByIdDesc(userId, Limit.of(LIST))
			.stream()
			.map((one) -> new Item(one.getId(), one.getType(), this.json.readTree(one.getPayload()),
					one.getCreatedAt(), one.getReadAt() != null))
			.toList();
		return new NotificationsView(this.notifications.countByUserIdAndReadAtIsNull(userId), items, now);
	}

	/** @param upTo the newest one that the player has seen. Newer ones stay unread. */
	@Transactional
	public NotificationsView markAsRead(Long userId, Long upTo) {
		if (this.notifications.markAsRead(userId, upTo, this.clock.instant()) > 0) {
			// For the other tabs of this player
			this.events.publishEvent(new NotificationsChangedEvent(userId));
		}
		return get(userId);
	}

}
