package com.coderoyale.auth.service;

import java.time.Duration;

import com.coderoyale.user.service.MyProfile;

/** A signed-in player. The refresh token belongs in the cookie, never in a response body. */
public record Session(String accessToken, Duration accessTokenLifetime, String refreshToken, MyProfile profile) {

	@Override
	public String toString() {
		return "Session[" + this.profile.username() + "]";
	}

}
