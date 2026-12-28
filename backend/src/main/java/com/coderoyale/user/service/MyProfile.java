package com.coderoyale.user.service;

import java.time.Instant;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

import com.coderoyale.user.domain.AccountKind;
import com.coderoyale.user.domain.Role;
import com.coderoyale.user.domain.RoleName;
import com.coderoyale.user.domain.User;
import com.coderoyale.user.domain.UserProfile;

/**
 * What a player may see about their own account.
 *
 * @param guest whether this account has no email and no password yet
 * @param email empty for guests
 */
public record MyProfile(String username, boolean guest, String email, String displayName, String avatarKey, String bio,
		SortedSet<RoleName> roles, Instant memberSince) {

	static MyProfile of(UserProfile profile) {
		User user = profile.getUser();
		return new MyProfile(user.getUsername(), user.getKind() == AccountKind.GUEST, user.getEmail(),
				profile.getDisplayName(), profile.getAvatarKey(), profile.getBio(),
				user.getRoles().stream().map(Role::getName).collect(Collectors.toCollection(TreeSet::new)),
				user.getCreatedAt());
	}

}
