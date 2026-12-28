package com.coderoyale.auth.api;

import java.time.Duration;

import com.coderoyale.auth.service.AuthProperties;
import com.coderoyale.auth.service.AuthService;
import com.coderoyale.auth.service.Session;
import com.coderoyale.common.web.ApiException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(AuthController.PATH)
@Tag(name = "Sign-in")
@SecurityRequirements
class AuthController {

	static final String PATH = "/api/v1/auth";

	private static final String COOKIE = "refresh_token";

	private final AuthService auth;

	private final AuthProperties properties;

	AuthController(AuthService auth, AuthProperties properties) {
		this.auth = auth;
		this.properties = properties;
	}

	@PostMapping("/register")
	@Operation(summary = "Create an account and sign in")
	ResponseEntity<SessionResponse> register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
		return signedIn(HttpStatus.CREATED,
				this.auth.register(body.email(), body.username(), body.password(), request.getRemoteAddr()));
	}

	@PostMapping("/guest")
	@Operation(summary = "Try the game without an account. The guest is signed in like any other player")
	ResponseEntity<SessionResponse> playAsGuest(HttpServletRequest request) {
		return signedIn(HttpStatus.CREATED, this.auth.playAsGuest(request.getRemoteAddr()));
	}

	@PostMapping("/login")
	@Operation(summary = "Sign in")
	ResponseEntity<SessionResponse> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
		return signedIn(HttpStatus.OK, this.auth.login(body.email(), body.password(), request.getRemoteAddr()));
	}

	@PostMapping("/refresh")
	@Operation(summary = "Get a new access token with the sign-in cookie")
	SessionResponse refresh(@Parameter(hidden = true) @CookieValue(name = COOKIE, defaultValue = "") String token) {
		return this.auth.refresh(token)
			.map(SessionResponse::of)
			.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in.")
				.withHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)));
	}

	@PostMapping("/logout")
	@Operation(summary = "Sign out in this browser")
	ResponseEntity<Void> logout(@Parameter(hidden = true) @CookieValue(name = COOKIE, defaultValue = "") String token) {
		this.auth.logout(token);
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
	}

	private ResponseEntity<SessionResponse> signedIn(HttpStatus status, Session session) {
		return ResponseEntity.status(status)
			.header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), this.properties.refreshTokenLifetime()))
			.body(SessionResponse.of(session));
	}

	/**
	 * JavaScript cannot read this cookie (HttpOnly), other websites cannot trigger it
	 * (SameSite), and the browser sends it only to the sign-in endpoints (Path).
	 */
	private String cookie(String value, Duration lifetime) {
		return ResponseCookie.from(COOKIE, value)
			.httpOnly(true)
			.secure(this.properties.secureCookie())
			.sameSite("Strict")
			.path(PATH)
			.maxAge(lifetime)
			.build()
			.toString();
	}

}
