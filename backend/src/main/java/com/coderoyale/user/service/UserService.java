package com.coderoyale.user.service;

import java.time.Clock;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.user.domain.AccountKind;
import com.coderoyale.user.domain.Avatar;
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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class UserService {

	private static final List<Avatar> FREE_AVATARS = Arrays.stream(Avatar.values())
		.filter((avatar) -> avatar.getPrice() == 0)
		.toList();

	private static final String COMPUTER_USERNAME = "Royale-Bot";

	private static final String COMPUTER_NAME = "Royale Bot";

	private final UserRepository users;

	private final UserProfileRepository profiles;

	private final UserStatisticsRepository statistics;

	private final RoleRepository roles;

	private final AvatarService avatars;

	private final TransactionTemplate transaction;

	private final Clock clock;

	UserService(UserRepository users, UserProfileRepository profiles, UserStatisticsRepository statistics,
			RoleRepository roles, AvatarService avatars, TransactionTemplate transaction, Clock clock) {
		this.users = users;
		this.profiles = profiles;
		this.statistics = statistics;
		this.roles = roles;
		this.avatars = avatars;
		this.transaction = transaction;
		this.clock = clock;
	}

	/** Creates a player. Nobody can become an admin by signing up. */
	@Transactional
	public Long create(String email, String username, String passwordHash) {
		return add(User.player(email, username, passwordHash, playerRole(), this.clock.instant()), username,
				chooseAvatar(username));
	}

	/** Creates an account without email and password. */
	@Transactional
	public Long createGuest(String username) {
		return add(User.guest(username, playerRole(), this.clock.instant()), username, chooseAvatar(username));
	}

	/**
	 * Turns a guest into a player. The new name replaces the old one everywhere, and everything that
	 * the guest has earned stays.
	 */
	@Transactional
	public MyProfile signUpGuest(Long userId, String email, String username, String passwordHash) {
		User user = this.users.findForChange(userId).orElseThrow(UserService::noAccount);
		if (user.getKind() != AccountKind.GUEST) {
			throw new ApiException(HttpStatus.CONFLICT, "You have an account already.");
		}
		UserProfile profile = findProfile(userId);
		if (profile.getDisplayName().equals(user.getUsername())) {
			profile.setDisplayName(username);
		}
		user.signUp(email, username, passwordHash);
		save(user);
		return MyProfile.of(profile);
	}

	/**
	 * The account of the computer. Must not be called in a transaction: if two players need it for
	 * the first time at the same moment, the database refuses one of the two new accounts.
	 */
	@Transactional(propagation = Propagation.NEVER)
	public Long getComputerId() {
		return this.users.findIdOfComputer().orElseGet(() -> {
			try {
				return this.transaction.execute((status) -> add(
						User.computer(COMPUTER_USERNAME, playerRole(), this.clock.instant()), COMPUTER_NAME,
						Avatar.ROBOT));
			}
			catch (RuntimeException ex) {
				return this.users.findIdOfComputer().orElseThrow(() -> ex);
			}
		});
	}

	private Role playerRole() {
		return this.roles.findByName(RoleName.PLAYER).orElseThrow();
	}

	private static Avatar chooseAvatar(String username) {
		return FREE_AVATARS.get(Math.floorMod(username.hashCode(), FREE_AVATARS.size()));
	}

	private Long add(User user, String displayName, Avatar avatar) {
		save(user);
		this.profiles.save(new UserProfile(user, displayName, avatar.getKey()));
		this.statistics.save(new UserStatistics(user));
		return user.getId();
	}

	private void save(User user) {
		try {
			this.users.saveAndFlush(user);
		}
		catch (DataIntegrityViolationException ex) {
			throw alreadyTaken(ex);
		}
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
			Avatar avatar = Avatar.find(avatarKey)
				.orElseThrow(() -> ApiException.forField(HttpStatus.BAD_REQUEST, "avatarKey",
						"Choose one of the shown avatars"));
			if (!this.avatars.owns(userId, avatar)) {
				throw ApiException.forField(HttpStatus.BAD_REQUEST, "avatarKey", "Buy this avatar first");
			}
			profile.setAvatarKey(avatar.getKey());
		}
		return MyProfile.of(profile);
	}

	@Transactional(readOnly = true)
	public PublicProfile getPublicProfile(String username) {
		UserProfile profile = findProfile(username);
		return PublicProfile.of(profile, this.statistics.findById(profile.getUserId()).orElseThrow());
	}

	/** Blocked players look like unknown ones. */
	@Transactional(readOnly = true)
	public Long getId(String username) {
		return findProfile(username).getUserId();
	}

	@Transactional(readOnly = true)
	public List<Long> findBlockedIds() {
		return this.users.findIds(UserStatus.BLOCKED);
	}

	/** Access tokens stay valid for a few minutes after an account is blocked, so battles ask again. */
	@Transactional(readOnly = true)
	public PlayerCard getActivePlayer(Long userId) {
		UserProfile profile = findProfile(userId);
		if (!isActive(profile.getUser())) {
			throw new ApiException(HttpStatus.FORBIDDEN, "This account is blocked.");
		}
		return PlayerCard.of(profile, this.statistics.findById(userId).orElseThrow());
	}

	/** The players by their ids. */
	@Transactional(readOnly = true)
	public Map<Long, PlayerCard> getPlayers(Collection<Long> userIds) {
		Map<Long, UserStatistics> numbers = this.statistics.findAllById(userIds)
			.stream()
			.collect(Collectors.toMap(UserStatistics::getUserId, (statistics) -> statistics));
		return this.profiles.findAllWithUser(userIds)
			.stream()
			.map((profile) -> PlayerCard.of(profile, numbers.get(profile.getUserId())))
			.collect(Collectors.toMap(PlayerCard::userId, (player) -> player));
	}

	private UserProfile findProfile(String username) {
		return this.profiles.findByUsername(username)
			.filter((profile) -> isActive(profile.getUser()))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "There is no player with this name."));
	}

	private UserProfile findProfile(Long userId) {
		return this.profiles.findWithUser(userId).orElseThrow(UserService::noAccount);
	}

	private static ApiException noAccount() {
		return new ApiException(HttpStatus.NOT_FOUND, "This account no longer exists.");
	}

	private static boolean isActive(User user) {
		return user.getStatus() == UserStatus.ACTIVE;
	}

}
