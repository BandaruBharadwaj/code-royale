package com.coderoyale.user.service;

import java.time.Instant;

import com.coderoyale.user.domain.UserProfile;

/** What other players may see. It must never contain the email address. */
public record PublicProfile(String username, String displayName, String avatarKey, String bio, Instant memberSince) {

	static PublicProfile of(UserProfile profile) {
		return new PublicProfile(profile.getUser().getUsername(), profile.getDisplayName(), profile.getAvatarKey(),
				profile.getBio(), profile.getUser().getCreatedAt());
	}

}
