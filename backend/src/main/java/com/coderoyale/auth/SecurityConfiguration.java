package com.coderoyale.auth;

import com.coderoyale.auth.service.AccessTokens;
import com.coderoyale.auth.service.AuthProperties;
import com.coderoyale.user.domain.RoleName;

import jakarta.servlet.DispatcherType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/** Decides which addresses are open. Everything that is not listed here needs a sign-in. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
class SecurityConfiguration {

	@Bean
	SecurityFilterChain security(HttpSecurity http, JwtDecoder decoder, SecurityErrors errors) {
		return http
			.authorizeHttpRequests((requests) -> requests
				// Lets Spring show its error answer. Browsers cannot send this kind of request.
				.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/v1/status", "/actuator/health", "/v3/api-docs/**",
						"/swagger-ui.html", "/swagger-ui/**")
				.permitAll()
				// Browsers cannot send a token while they open a live connection. LiveAccess asks for it
				// afterwards, and nothing can be read before.
				.requestMatchers(HttpMethod.GET, "/ws")
				.permitAll()
				.requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/guest", "/api/v1/auth/login",
						"/api/v1/auth/refresh", "/api/v1/auth/logout")
				.permitAll()
				.requestMatchers("/api/v1/admin/**")
				.hasRole(RoleName.ADMIN.name())
				.anyRequest()
				.authenticated())
			.oauth2ResourceServer((server) -> server
				.jwt((jwt) -> jwt.decoder(decoder).jwtAuthenticationConverter(rolesFromToken()))
				.authenticationEntryPoint(errors)
				.accessDeniedHandler(errors))
			.exceptionHandling((handling) -> handling.authenticationEntryPoint(errors).accessDeniedHandler(errors))
			// No server sessions: every request proves itself with its token
			.sessionManagement((session) -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.requestCache(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			// CSRF attacks abuse cookies that the browser adds by itself. Requests here need the
			// Authorization header instead, and the sign-in cookie is SameSite=Strict.
			.csrf(AbstractHttpConfigurer::disable)
			.build();
	}

	private static JwtAuthenticationConverter rolesFromToken() {
		JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
		roles.setAuthoritiesClaimName(AccessTokens.ROLES_CLAIM);
		roles.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(roles);
		return converter;
	}

	@Bean
	JwtDecoder jwtDecoder(AccessTokens accessTokens) {
		return accessTokens.decoder();
	}

	/** Deliberately slow, so that stolen hashes are expensive to crack. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder(12);
	}

}
