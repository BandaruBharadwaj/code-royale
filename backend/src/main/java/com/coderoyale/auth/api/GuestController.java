package com.coderoyale.auth.api;

import com.coderoyale.auth.service.AuthService;
import com.coderoyale.user.service.MyProfile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Apart from the other sign-in requests, because this one needs a guest who is signed in. */
@RestController
@RequestMapping("/api/v1/users/me/account")
@Tag(name = "Sign-in")
class GuestController {

	private final AuthService auth;

	GuestController(AuthService auth) {
		this.auth = auth;
	}

	@PostMapping
	@Operation(summary = "Turn your guest account into a real one. You keep everything you have earned")
	MyProfile signUp(@Valid @RequestBody RegisterRequest body, @AuthenticationPrincipal Jwt token,
			HttpServletRequest request) {
		return this.auth.signUpGuest(Long.valueOf(token.getSubject()), body.email(), body.username(), body.password(),
				request.getRemoteAddr());
	}

}
