package com.coderoyale.user.domain;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An avatar that a player has paid for. The database allows each of them only once per player. */
@Entity
@Table(name = "bought_avatars")
public class BoughtAvatar {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	private String avatarKey;

	/** What it cost at that time. */
	private int price;

	private Instant boughtAt;

	protected BoughtAvatar() {
	}

	public BoughtAvatar(Long userId, Avatar avatar, Instant boughtAt) {
		this.userId = userId;
		this.avatarKey = avatar.getKey();
		this.price = avatar.getPrice();
		this.boughtAt = boughtAt;
	}

	public Long getId() {
		return this.id;
	}

	public Long getUserId() {
		return this.userId;
	}

	public String getAvatarKey() {
		return this.avatarKey;
	}

	public int getPrice() {
		return this.price;
	}

	public Instant getBoughtAt() {
		return this.boughtAt;
	}

}
