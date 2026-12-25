package com.coderoyale.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import javax.crypto.spec.SecretKeySpec;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Who may open what, and what happens with forged access tokens. */
@ApplicationTest
class AccessRulesTest {

	private static final String TEST_SECRET = "only-for-tests-only-for-tests-only-for-tests";

	/** Every other endpoint must need a sign-in. Think twice before adding one here. */
	private static final List<String> OPEN = List.of("GET /api/v1/status", "POST /api/v1/auth/register",
			"POST /api/v1/auth/login", "POST /api/v1/auth/refresh", "POST /api/v1/auth/logout");

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping endpoints;

	private Browser browser;

	@BeforeEach
	void openBrowser() {
		this.browser = new Browser(this.mvc);
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from users").update();
		this.clock.reset();
	}

	@Test
	void everyEndpointNeedsSignInUnlessListed() {
		List<String> open = new ArrayList<>();
		int checked = 0;
		for (var mapping : this.endpoints.getHandlerMethods().keySet()) {
			for (String path : mapping.getPatternValues()) {
				for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
					if (path.startsWith("/api/")) {
						checked++;
						int status = this.browser
							.send(HttpMethod.valueOf(method.name()), path.replaceAll("\\{[^}]+}", "x"), null)
							.getResponse()
							.getStatus();
						if (status != 401 || path.startsWith("/api/v1/auth/")) {
							open.add(method + " " + path);
						}
					}
				}
			}
		}
		assertThat(checked).isGreaterThan(OPEN.size());
		assertThat(open).containsExactlyInAnyOrderElementsOf(OPEN);
	}

	@Test
	void adminAreaIsOnlyForAdmins() {
		String adminPage = "/api/v1/admin/questions";
		assertThat(this.browser.get(adminPage)).hasStatus(HttpStatus.UNAUTHORIZED);

		this.browser.register("Asha");
		assertThat(this.browser.get(adminPage)).hasStatus(HttpStatus.FORBIDDEN)
			.hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);

		this.jdbc.sql("""
				insert into user_roles select users.id, roles.id from users, roles
				where users.username = 'Asha' and roles.name = 'ADMIN'""").update();
		this.browser.refresh();
		// Allowed in. The page itself does not exist before Phase 5.
		assertThat(this.browser.get(adminPage)).hasStatus(HttpStatus.NOT_FOUND);

		this.jdbc.sql("delete from user_roles where role_id = (select id from roles where name = 'ADMIN')").update();
		this.browser.refresh();
		assertThat(this.browser.get(adminPage)).hasStatus(HttpStatus.FORBIDDEN);
	}

	@Test
	void unknownAddressIsNotFoundOnlyAfterSignIn() {
		assertThat(this.browser.get("/api/v1/nothing")).hasStatus(HttpStatus.UNAUTHORIZED);

		this.browser.register("Asha");
		assertThat(this.browser.get("/api/v1/nothing")).hasStatus(HttpStatus.NOT_FOUND)
			.hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
	}

	@Test
	void ownTestTokenIsAccepted() {
		// Proves that the forged tokens below fail for the right reason
		useToken(token(TEST_SECRET, "code-royale", this.clock.instant().plus(Duration.ofMinutes(5)), "PLAYER"));

		assertThat(this.browser.get("/api/v1/users/me")).hasStatusOk();
	}

	@Test
	void tokenSignedByAnotherServerIsRefused() {
		useToken(token("another-secret-another-secret-another-secret", "code-royale",
				this.clock.instant().plus(Duration.ofMinutes(5)), "ADMIN"));

		assertRefused();
	}

	@Test
	void tokenFromAnotherIssuerIsRefused() {
		useToken(token(TEST_SECRET, "someone-else", this.clock.instant().plus(Duration.ofMinutes(5)), "PLAYER"));

		assertRefused();
	}

	@Test
	void expiredTokenIsRefusedWithoutGracePeriod() {
		useToken(token(TEST_SECRET, "code-royale", this.clock.instant().minusSeconds(2), "PLAYER"));

		assertRefused();
	}

	@Test
	void tokenWithoutSignatureIsRefused() {
		this.browser.register("Eve");
		String[] parts = this.browser.getAccessToken().split("\\.");

		this.browser.setAccessToken(encode("{\"alg\":\"none\"}") + "." + parts[1] + ".");

		assertRefused();
	}

	@Test
	void playerCannotEditTheirOwnTokenToBecomeAdmin() {
		this.browser.register("Eve");
		String[] parts = this.browser.getAccessToken().split("\\.");
		String claims = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
		assertThat(claims).contains("PLAYER").doesNotContain("example.com");

		this.browser.setAccessToken(parts[0] + "." + encode(claims.replace("PLAYER", "ADMIN")) + "." + parts[2]);

		assertRefused();
	}

	@Test
	void refreshTokenIsNotAnAccessToken() {
		this.browser.register("Asha");

		this.browser.setAccessToken(this.browser.getRefreshToken());

		assertRefused();
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api/v1/../v1/admin/questions", "/api/v1/admin//questions", "/api/v1/admin/questions/",
			"/api/v1/ADMIN/questions", "/api/v1/admin;x=1/questions", "/actuator/env", "/actuator", "/error" })
	void unusualSpellingsOpenNothing(String path) {
		assertThat(this.browser.get(path).getResponse().getStatus()).isIn(400, 401);
	}

	private void assertRefused() {
		assertThat(this.browser.get("/api/v1/users/me")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(this.browser.get("/api/v1/admin/questions")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private void useToken(String token) {
		this.browser.setAccessToken(token);
	}

	private String token(String secret, String issuer, Instant expiresAt, String role) {
		this.browser.register("Asha");
		Long userId = this.jdbc.sql("select id from users").query(Long.class).single();
		var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(issuer)
			.subject(userId.toString())
			.issuedAt(expiresAt.minusSeconds(600))
			.expiresAt(expiresAt)
			.claim("roles", List.of(role))
			.build();
		return NimbusJwtEncoder.withSecretKey(key)
			.build()
			.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
	}

	private static String encode(String text) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
	}

}
