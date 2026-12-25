package com.coderoyale.auth.domain;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One signed-in browser. Only the hash is stored, so a stolen database signs nobody in. */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	private String tokenHash;

	private Instant createdAt;

	private Instant expiresAt;

	private Instant revokedAt;

	protected RefreshToken() {
	}

	public RefreshToken(Long userId, String tokenHash, Instant createdAt, Instant expiresAt) {
		this.userId = userId;
		this.tokenHash = tokenHash;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
	}

	public Long getUserId() {
		return this.userId;
	}

	public boolean isUsableAt(Instant time) {
		return this.revokedAt == null && time.isBefore(this.expiresAt);
	}

}
