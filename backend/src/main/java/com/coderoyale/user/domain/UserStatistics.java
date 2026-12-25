package com.coderoyale.user.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** What a player has reached. It shares its id with the {@link User}. */
@Entity
@Table(name = "user_statistics")
public class UserStatistics {

	/** Where everybody begins, as in chess. */
	public static final int FIRST_RATING = 1000;

	@Id
	private Long userId;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User user;

	private int rating;

	protected UserStatistics() {
	}

	public UserStatistics(User user) {
		this.user = user;
		this.rating = FIRST_RATING;
	}

	public Long getUserId() {
		return this.userId;
	}

	public int getRating() {
		return this.rating;
	}

}
