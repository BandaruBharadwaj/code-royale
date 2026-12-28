package com.coderoyale.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import com.coderoyale.auth.domain.RefreshToken;
import com.coderoyale.auth.repository.RefreshTokenRepository;
import com.coderoyale.common.AttemptLimiter;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.user.service.Credentials;
import com.coderoyale.user.service.MyProfile;
import com.coderoyale.user.service.UserService;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AuthService {

	private static final Duration LOGIN_PERIOD = Duration.ofMinutes(15);

	private static final int LOGINS_PER_ACCOUNT = 10;

	/** Generous, because a whole classroom can share one address. */
	private static final int LOGINS_PER_ADDRESS = 100;

	private static final Duration REGISTRATION_PERIOD = Duration.ofHours(1);

	private static final int REGISTRATIONS_PER_ADDRESS = 100;

	/** Without signs that look alike. */
	private static final String GUEST_SIGNS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

	private static final int GUEST_SIGNS_IN_NAME = 6;

	private final SecureRandom random = new SecureRandom();

	private final UserService users;

	private final RefreshTokenRepository refreshTokens;

	private final AccessTokens accessTokens;

	private final AttemptLimiter limiter;

	private final PasswordEncoder passwordEncoder;

	private final TransactionTemplate transaction;

	private final Clock clock;

	private final Duration refreshTokenLifetime;

	/** Checked when an email is unknown, so that the answer takes equally long. */
	private final String hashOfNobody;

	AuthService(UserService users, RefreshTokenRepository refreshTokens, AccessTokens accessTokens,
			AttemptLimiter limiter, PasswordEncoder passwordEncoder, TransactionTemplate transaction, Clock clock,
			AuthProperties properties) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.accessTokens = accessTokens;
		this.limiter = limiter;
		this.passwordEncoder = passwordEncoder;
		this.transaction = transaction;
		this.clock = clock;
		this.refreshTokenLifetime = properties.refreshTokenLifetime();
		this.hashOfNobody = passwordEncoder.encode(randomToken());
	}

	public Session register(String email, String username, String password, String address) {
		countRegistration(address);
		Long userId = this.users.create(email, username, this.passwordEncoder.encode(password));
		return open(userId);
	}

	/**
	 * For somebody who only wants to try the game. The account works like any other, but nobody can
	 * sign in to it again, unless the guest signs up later.
	 */
	public Session playAsGuest(String address) {
		countRegistration(address);
		return open(this.users.createGuest("Guest-" + randomSigns()));
	}

	/** Keeps the progress of a guest. */
	public MyProfile signUpGuest(Long userId, String email, String username, String password, String address) {
		countRegistration(address);
		return this.users.signUpGuest(userId, email, username, this.passwordEncoder.encode(password));
	}

	/** Guests count too. Otherwise, somebody could fill the database with them. */
	private void countRegistration(String address) {
		this.limiter.count("register " + address, REGISTRATIONS_PER_ADDRESS, REGISTRATION_PERIOD);
	}

	/** There are 900 million possibilities, so nobody meets a name that exists. */
	private String randomSigns() {
		return this.random.ints(GUEST_SIGNS_IN_NAME, 0, GUEST_SIGNS.length())
			.mapToObj((i) -> GUEST_SIGNS.substring(i, i + 1))
			.collect(Collectors.joining());
	}

	public Session login(String email, String password, String address) {
		String addressKey = "login " + address;
		String accountKey = addressKey + " " + email.toLowerCase(Locale.ROOT);
		this.limiter.count(addressKey, LOGINS_PER_ADDRESS, LOGIN_PERIOD);
		this.limiter.count(accountKey, LOGINS_PER_ACCOUNT, LOGIN_PERIOD);

		Optional<Credentials> credentials = this.users.findCredentials(email);
		String hash = credentials.map(Credentials::passwordHash).orElse(this.hashOfNobody);
		boolean correct = this.passwordEncoder.matches(password, hash);
		if (credentials.isEmpty() || !correct) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is wrong.");
		}
		this.limiter.takeBack(addressKey);
		this.limiter.reset(accountKey);
		if (!credentials.get().active()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "This account is blocked.");
		}
		return open(credentials.get().userId());
	}

	/** Gives a new access token to a browser that is still signed in. */
	public Optional<Session> refresh(String refreshToken) {
		return this.refreshTokens.findByTokenHash(hash(refreshToken))
			.filter((token) -> token.isUsableAt(this.clock.instant()))
			.flatMap((token) -> this.users.findActive(token.getUserId())
				.map((profile) -> session(token.getUserId(), refreshToken, profile)));
	}

	public void logout(String refreshToken) {
		this.transaction.executeWithoutResult(
				(status) -> this.refreshTokens.revoke(hash(refreshToken), this.clock.instant()));
	}

	private Session open(Long userId) {
		String refreshToken = randomToken();
		Instant now = this.clock.instant();
		this.transaction.executeWithoutResult((status) -> {
			this.refreshTokens.deleteExpired(userId, now);
			this.refreshTokens
				.save(new RefreshToken(userId, hash(refreshToken), now, now.plus(this.refreshTokenLifetime)));
		});
		return session(userId, refreshToken, this.users.getMyProfile(userId));
	}

	private Session session(Long userId, String refreshToken, MyProfile profile) {
		return new Session(this.accessTokens.create(userId, profile.roles()), this.accessTokens.getLifetime(),
				refreshToken, profile);
	}

	private String randomToken() {
		byte[] bytes = new byte[32];
		this.random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** A fast hash is enough here: unlike a password, 32 random bytes cannot be guessed. */
	private static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
