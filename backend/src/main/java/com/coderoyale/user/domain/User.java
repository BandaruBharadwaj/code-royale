package com.coderoyale.user.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

/** An account. What other players see is in {@link UserProfile}. */
@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	private AccountKind kind;

	/** Only players have an email and a password. */
	private String email;

	private String username;

	private String passwordHash;

	@Enumerated(EnumType.STRING)
	private UserStatus status;

	private Instant createdAt;

	@ManyToMany
	@JoinTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"),
			inverseJoinColumns = @JoinColumn(name = "role_id"))
	private Set<Role> roles = new HashSet<>();

	protected User() {
	}

	private User(AccountKind kind, String username, Role role, Instant createdAt) {
		this.kind = kind;
		this.username = username;
		this.status = UserStatus.ACTIVE;
		this.createdAt = createdAt;
		this.roles.add(role);
	}

	public static User player(String email, String username, String passwordHash, Role role, Instant createdAt) {
		User user = new User(AccountKind.PLAYER, username, role, createdAt);
		user.email = email;
		user.passwordHash = passwordHash;
		return user;
	}

	/** Somebody who only wants to try the game. Nobody can sign in to this account again. */
	public static User guest(String username, Role role, Instant createdAt) {
		return new User(AccountKind.GUEST, username, role, createdAt);
	}

	public static User computer(String username, Role role, Instant createdAt) {
		return new User(AccountKind.COMPUTER, username, role, createdAt);
	}

	/** Turns a guest into a player who can sign in. */
	public void signUp(String email, String username, String passwordHash) {
		if (this.kind != AccountKind.GUEST) {
			throw new IllegalStateException("Only guests can sign up");
		}
		this.kind = AccountKind.PLAYER;
		this.email = email;
		this.username = username;
		this.passwordHash = passwordHash;
	}

	public Long getId() {
		return this.id;
	}

	public AccountKind getKind() {
		return this.kind;
	}

	/** Empty for guests and the computer. */
	public String getEmail() {
		return this.email;
	}

	public String getUsername() {
		return this.username;
	}

	public String getPasswordHash() {
		return this.passwordHash;
	}

	public UserStatus getStatus() {
		return this.status;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

	public Set<Role> getRoles() {
		return Set.copyOf(this.roles);
	}

}
