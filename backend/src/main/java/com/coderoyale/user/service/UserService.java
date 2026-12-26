package com.coderoyale.user.service;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.user.domain.Role;
import com.coderoyale.user.domain.RoleName;
import com.coderoyale.user.domain.User;
import com.coderoyale.user.domain.UserProfile;
import com.coderoyale.user.domain.UserStatistics;
import com.coderoyale.user.domain.UserStatus;
import com.coderoyale.user.repository.RoleRepository;
import com.coderoyale.user.repository.UserProfileRepository;
import com.coderoyale.user.repository.UserRepository;
import com.coderoyale.user.repository.UserStatisticsRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	/** Free for everyone. The website has a drawing for each of them. */
	static final List<String> STARTER_AVATARS = List.of("bolt", "crown", "shield", "flame", "star", "gem");

	private final UserRepository users;

	private final UserProfileRepository profiles;

	private final UserStatisticsRepository statistics;

	private final RoleRepository roles;

	private final Clock clock;

	UserService(UserRepository users, UserProfileRepository profiles, UserStatisticsRepository statistics,
			RoleRepository roles, Clock clock) {
		this.users = users;
		this.profiles = profiles;
		this.statistics = statistics;
		this.roles = roles;
		this.clock = clock;
	}

	/** Creates a player. Nobody can become an admin by signing up. */
	@Transactional
	public Long create(String email, String username, String passwordHash) {
		Role player = this.roles.findByName(RoleName.PLAYER).orElseThrow();
		User user = new User(email, username, passwordHash, player, this.clock.instant());
		try {
			this.users.saveAndFlush(user);
		}
		catch (DataIntegrityViolationException ex) {
			throw alreadyTaken(ex);
		}
		String avatar = STARTER_AVATARS.get(Math.floorMod(username.hashCode(), STARTER_AVATARS.size()));
		this.profiles.save(new UserProfile(user, username, avatar));
		this.statistics.save(new UserStatistics(user));
		return user.getId();
	}

	/**
	 * Asking first whether a name is free would not be enough: two people could ask at the
	 * same moment. The database decides, and this only explains its answer.
	 */
	private RuntimeException alreadyTaken(DataIntegrityViolationException ex) {
		String reason = String.valueOf(ex.getMostSpecificCause().getMessage());
		if (reason.contains("users_username_unique")) {
			return ApiException.forField(HttpStatus.CONFLICT, "username", "This username is already taken");
		}
		if (reason.contains("users_email_unique")) {
			return ApiException.forField(HttpStatus.CONFLICT, "email", "There is already an account with this email");
		}
		return ex;
	}

	@Transactional(readOnly = true)
	public Optional<Credentials> findCredentials(String email) {
		return this.users.findByEmail(email)
			.map((user) -> new Credentials(user.getId(), user.getPasswordHash(), isActive(user)));
	}

	/** Empty if the account does not exist or is blocked. */
	@Transactional(readOnly = true)
	public Optional<MyProfile> findActive(Long userId) {
		return this.profiles.findWithUser(userId).filter((profile) -> isActive(profile.getUser())).map(MyProfile::of);
	}

	@Transactional(readOnly = true)
	public MyProfile getMyProfile(Long userId) {
		return MyProfile.of(findProfile(userId));
	}

	/** A value of null means "leave it as it is". */
	@Transactional
	public MyProfile updateProfile(Long userId, String displayName, String bio, String avatarKey) {
		UserProfile profile = findProfile(userId);
		if (displayName != null) {
			profile.setDisplayName(displayName.strip());
		}
		if (bio != null) {
			profile.setBio(bio.isBlank() ? null : bio.strip());
		}
		if (avatarKey != null) {
			if (!STARTER_AVATARS.contains(avatarKey)) {
				throw ApiException.forField(HttpStatus.BAD_REQUEST, "avatarKey", "Choose one of the shown avatars");
			}
			profile.setAvatarKey(avatarKey);
		}
		return MyProfile.of(profile);
	}

	@Transactional(readOnly = true)
	public PublicProfile getPublicProfile(String username) {
		return this.profiles.findByUsername(username)
			.filter((profile) -> isActive(profile.getUser()))
			.map((profile) -> PublicProfile.of(profile,
					this.statistics.findById(profile.getUserId()).orElseThrow()))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "There is no player with this name."));
	}

	/** Access tokens stay valid for a few minutes after an account is blocked, so battles ask again. */
	@Transactional(readOnly = true)
	public PlayerCard getActivePlayer(Long userId) {
		UserProfile profile = findProfile(userId);
		if (!isActive(profile.getUser())) {
			throw new ApiException(HttpStatus.FORBIDDEN, "This account is blocked.");
		}
		return PlayerCard.of(profile, this.statistics.findById(userId).orElseThrow().getRating());
	}

	/** The players by their ids. */
	@Transactional(readOnly = true)
	public Map<Long, PlayerCard> getPlayers(Collection<Long> userIds) {
		Map<Long, Integer> ratings = this.statistics.findAllById(userIds)
			.stream()
			.collect(Collectors.toMap(UserStatistics::getUserId, UserStatistics::getRating));
		return this.profiles.findAllWithUser(userIds)
			.stream()
			.map((profile) -> PlayerCard.of(profile, ratings.get(profile.getUserId())))
			.collect(Collectors.toMap(PlayerCard::userId, (player) -> player));
	}

	private UserProfile findProfile(Long userId) {
		return this.profiles.findWithUser(userId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "This account no longer exists."));
	}

	private static boolean isActive(User user) {
		return user.getStatus() == UserStatus.ACTIVE;
	}

}
