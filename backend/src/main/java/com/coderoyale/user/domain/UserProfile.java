package com.coderoyale.user.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** The public side of an account. It shares its id with the {@link User}. */
@Entity
@Table(name = "user_profiles")
public class UserProfile {

	@Id
	private Long userId;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User user;

	private String displayName;

	private String avatarKey;

	private String bio;

	protected UserProfile() {
	}

	public UserProfile(User user, String displayName, String avatarKey) {
		this.user = user;
		this.displayName = displayName;
		this.avatarKey = avatarKey;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public void setAvatarKey(String avatarKey) {
		this.avatarKey = avatarKey;
	}

	public void setBio(String bio) {
		this.bio = bio;
	}

	public User getUser() {
		return this.user;
	}

	public Long getUserId() {
		return this.userId;
	}

	public String getDisplayName() {
		return this.displayName;
	}

	public String getAvatarKey() {
		return this.avatarKey;
	}

	public String getBio() {
		return this.bio;
	}

}
