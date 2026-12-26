package com.coderoyale.user.service;

import com.coderoyale.user.domain.UserProfile;
import com.coderoyale.user.domain.UserStatistics;

/** How a player appears to an opponent. The id is only for our own code. */
public record PlayerCard(Long userId, String username, String displayName, String avatarKey, int rating,
		int xp) {

	static PlayerCard of(UserProfile profile, UserStatistics statistics) {
		return new PlayerCard(profile.getUserId(), profile.getUser().getUsername(), profile.getDisplayName(),
				profile.getAvatarKey(), statistics.getRating(), statistics.getXpTotal());
	}

}
