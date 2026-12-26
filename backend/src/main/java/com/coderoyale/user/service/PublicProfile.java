package com.coderoyale.user.service;

import java.time.Instant;

import com.coderoyale.user.domain.Rank;
import com.coderoyale.user.domain.UserProfile;
import com.coderoyale.user.domain.UserStatistics;

/** What other players may see. It must never contain the email address. */
public record PublicProfile(String username, String displayName, String avatarKey, String bio, Instant memberSince,
		int rating, int wins, int losses, int draws, int xp, int level, Rank rank, int bestStreak) {

	static PublicProfile of(UserProfile profile, UserStatistics statistics) {
		Progress progress = Progress.at(statistics.getXpTotal());
		return new PublicProfile(profile.getUser().getUsername(), profile.getDisplayName(), profile.getAvatarKey(),
				profile.getBio(), profile.getUser().getCreatedAt(), statistics.getRating(), statistics.getWins(),
				statistics.getLosses(), statistics.getDraws(), progress.xp(), progress.level(), progress.rank(),
				statistics.getBestStreakDays());
	}

}
