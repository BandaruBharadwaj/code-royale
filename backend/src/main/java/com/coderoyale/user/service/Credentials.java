package com.coderoyale.user.service;

/** What the login needs to know about an account. Never leaves the backend. */
public record Credentials(Long userId, String passwordHash, boolean active) {

	@Override
	public String toString() {
		return "Credentials[userId=" + this.userId + "]";
	}

}
