package com.coderoyale.auth.service;

import java.time.Duration;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The "code-royale.auth" part of application.yaml. */
@Validated
@ConfigurationProperties("code-royale.auth")
public record AuthProperties(
		@NotNull @Size(min = 32,
				message = "JWT_SECRET is missing or shorter than 32 characters. Set it in infra/.env") String jwtSecret,
		@NotNull Duration accessTokenLifetime, @NotNull Duration refreshTokenLifetime, boolean secureCookie) {

	@Override
	public String toString() {
		return "AuthProperties";
	}

}
