package com.coderoyale.user.api;

import com.coderoyale.user.service.MyProfile;
import com.coderoyale.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The account is always taken from the token, so nobody can name another player's. */
@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "Profile")
class MyProfileController {

	private final UserService users;

	MyProfileController(UserService users) {
		this.users = users;
	}

	@GetMapping
	@Operation(summary = "Your own profile")
	MyProfile show(@AuthenticationPrincipal Jwt token) {
		return this.users.getMyProfile(userId(token));
	}

	@PatchMapping
	@Operation(summary = "Change display name, bio or avatar. Fields you leave out stay unchanged")
	MyProfile update(@AuthenticationPrincipal Jwt token, @Valid @RequestBody UpdateProfileRequest request) {
		return this.users.updateProfile(userId(token), request.displayName(), request.bio(), request.avatarKey());
	}

	private static Long userId(Jwt token) {
		return Long.valueOf(token.getSubject());
	}

}
