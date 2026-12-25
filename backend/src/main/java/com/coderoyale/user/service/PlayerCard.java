package com.coderoyale.user.service;

import com.coderoyale.user.domain.UserProfile;

/** How a player appears to an opponent. The id is only for our own code. */
public record PlayerCard(Long userId, String username, String displayName, String avatarKey, int rating) {

	static PlayerCard of(UserProfile profile, int rating) {
		return new PlayerCard(profile.getUserId(), profile.getUser().getUsername(), profile.getDisplayName(),
				profile.getAvatarKey(), rating);
	}

}
