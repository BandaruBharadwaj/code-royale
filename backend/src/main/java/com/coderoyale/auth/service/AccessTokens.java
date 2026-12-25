package com.coderoyale.auth.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.coderoyale.user.domain.RoleName;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates and checks access tokens (JWT). A token says who the player is and which roles
 * they have. Anyone can read it, but only this server can sign it.
 */
@Component
public class AccessTokens {

	public static final String ROLES_CLAIM = "roles";

	private static final String ISSUER = "code-royale";

	private final SecretKey key;

	private final JwtEncoder encoder;

	private final Duration lifetime;

	private final Clock clock;

	AccessTokens(AuthProperties properties, Clock clock) {
		this.key = new SecretKeySpec(properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		this.encoder = NimbusJwtEncoder.withSecretKey(this.key).algorithm(MacAlgorithm.HS256).build();
		this.lifetime = properties.accessTokenLifetime();
		this.clock = clock;
	}

	String create(Long userId, Collection<RoleName> roles) {
		Instant now = this.clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(ISSUER)
			.subject(userId.toString())
			.issuedAt(now)
			.expiresAt(now.plus(this.lifetime))
			.claim(ROLES_CLAIM, roles.stream().map(RoleName::name).toList())
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return this.encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	Duration getLifetime() {
		return this.lifetime;
	}

	/** Refuses tokens that are changed, expired, signed by someone else or not signed. */
	public JwtDecoder decoder() {
		JwtTimestampValidator notExpired = new JwtTimestampValidator(Duration.ZERO);
		notExpired.setClock(this.clock);
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(this.key).macAlgorithm(MacAlgorithm.HS256).build();
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(notExpired, new JwtIssuerValidator(ISSUER)));
		return decoder;
	}

}
