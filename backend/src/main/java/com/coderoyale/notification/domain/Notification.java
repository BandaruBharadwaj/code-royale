package com.coderoyale.notification.domain;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** News for one player. The database allows only one per player, type and source. */
@Entity
@Table(name = "notifications")
public class Notification {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	@Enumerated(EnumType.STRING)
	private NotificationType type;

	private String sourceId;

	@JdbcTypeCode(SqlTypes.JSON)
	private String payload;

	private Instant createdAt;

	private Instant readAt;

	protected Notification() {
	}

	/** @param payload JSON that the player may see */
	public Notification(Long userId, NotificationType type, String sourceId, String payload, Instant createdAt) {
		this.userId = userId;
		this.type = type;
		this.sourceId = sourceId;
		this.payload = payload;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return this.id;
	}

	public Long getUserId() {
		return this.userId;
	}

	public NotificationType getType() {
		return this.type;
	}

	public String getSourceId() {
		return this.sourceId;
	}

	public String getPayload() {
		return this.payload;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

	/** Empty until the player has seen it. */
	public Instant getReadAt() {
		return this.readAt;
	}

}
