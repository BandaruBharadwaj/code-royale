package com.coderoyale.auth.api;

import com.coderoyale.auth.service.Session;
import com.coderoyale.user.service.MyProfile;

record SessionResponse(String accessToken, long expiresInSeconds, MyProfile user) {

	static SessionResponse of(Session session) {
		return new SessionResponse(session.accessToken(), session.accessTokenLifetime().toSeconds(),
				session.profile());
	}

	@Override
	public String toString() {
		return "SessionResponse[" + this.user.username() + "]";
	}

}
