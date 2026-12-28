package com.coderoyale.user.service;

import com.coderoyale.user.domain.AccountKind;
import com.coderoyale.user.domain.UserProfile;
import com.coderoyale.user.domain.UserStatistics;

/**
 * How a player appears to an opponent. The id is only for our own code.
 *
 * @param rating empty for the computer, because it has none
 */
public record PlayerCard(Long userId, String username, String displayName, String avatarKey, Integer rating,
		int xp) {

	static PlayerCard of(UserProfile profile, UserStatistics statistics) {
		boolean isComputer = profile.getUser().getKind() == AccountKind.COMPUTER;
		return new PlayerCard(profile.getUserId(), profile.getUser().getUsername(), profile.getDisplayName(),
				profile.getAvatarKey(), isComputer ? null : statistics.getRating(), statistics.getXpTotal());
	}

}
