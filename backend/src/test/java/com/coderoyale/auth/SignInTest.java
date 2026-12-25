package com.coderoyale.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ApplicationTest
@ExtendWith(OutputCaptureExtension.class)
class SignInTest {

	private static final String REGISTER = "/api/v1/auth/register";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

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

	// Registration

	@Test
	void registeringSignsIn() {
		MvcTestResult result = this.browser.register("Asha");

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.expiresInSeconds").isEqualTo(900);
		assertThat(result).bodyJson().extractingPath("$.user.username").isEqualTo("Asha");
		assertThat(result).bodyJson().extractingPath("$.user.displayName").isEqualTo("Asha");
		assertThat(result).bodyJson().extractingPath("$.user.roles").asArray().containsExactly("PLAYER");
		assertThat(this.browser.get("/api/v1/users/me")).hasStatusOk();
	}

	@Test
	void signInCookieIsProtected() {
		Cookie cookie = this.browser.register("Asha").getResponse().getCookie("refresh_token");

		assertThat(cookie.isHttpOnly()).isTrue();
		assertThat(cookie.getSecure()).isTrue();
		assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
		assertThat(cookie.getPath()).isEqualTo("/api/v1/auth");
		assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofDays(14).toSeconds());
	}

	@Test
	void secretsAreStoredOnlyAsHashes() {
		MvcTestResult result = this.browser.register("Asha");

		String passwordHash = this.jdbc.sql("select password_hash from users").query(String.class).single();
		assertThat(passwordHash).startsWith("$2a$12$").doesNotContain(Browser.PASSWORD);
		String tokenHash = this.jdbc.sql("select token_hash from refresh_tokens").query(String.class).single();
		assertThat(tokenHash).hasSize(64).isNotEqualTo(this.browser.getRefreshToken());
		assertThat(Browser.text(result)).doesNotContain(passwordHash)
			.doesNotContain(this.browser.getRefreshToken())
			.doesNotContainIgnoringCase("password");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', nullValues = "null", value = { "email | null", "email | asha", "email | asha@example",
			"email | asha @example.com", "email | a@b@example.com", "email | asha@exam\\u0000ple.com",
			"username | null", "username | ab", "username | abcdefghijklmnopqrstu", "username | asha r",
			"username | asha\\n", "username | аsha", "password | null", "password | short",
			"password | ninechars" })
	void invalidInputIsExplainedPerField(String field, String value) {
		String json = """
				{ "email": "asha@example.com", "username": "Asha", "password": "correct horse battery" }""";
		String jsonValue = (value != null) ? '"' + value + '"' : "null";
		String changed = json.replaceFirst("\"" + field + "\": \"[^\"]*\"",
				Matcher.quoteReplacement("\"" + field + "\": " + jsonValue));

		MvcTestResult result = this.browser.send(HttpMethod.POST, REGISTER, changed);

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
			.hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys(field);
		assertThat(countUsers()).isZero();
	}

	@Test
	void passwordLimitCountsBytes() {
		// 40 characters, but 80 bytes: BCrypt would silently ignore the end
		assertThat(this.browser.signIn(REGISTER,
				Map.of("email", "asha@example.com", "username", "Asha", "password", "é".repeat(40))))
			.hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.browser.signIn(REGISTER,
				Map.of("email", "asha@example.com", "username", "Asha", "password", "é".repeat(36))))
			.hasStatus(HttpStatus.CREATED);
		assertThat(this.browser.login("asha@example.com", "é".repeat(36))).hasStatusOk();
	}

	@ParameterizedTest
	@CsvSource({ "ASHA@example.com, Somebody, email", "new@example.com, aSHA, username" })
	void takenNamesAreRefusedInAnySpelling(String email, String username, String field) {
		this.browser.register("Asha");

		MvcTestResult result = new Browser(this.mvc).signIn(REGISTER,
				Map.of("email", email, "username", username, "password", Browser.PASSWORD));

		assertThat(result).hasStatus(HttpStatus.CONFLICT);
		assertThat(result).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys(field);
		assertThat(countUsers()).isOne();
	}

	@Test
	void logFilesContainNoPersonalData(CapturedOutput output) {
		int start = output.length();
		this.browser.register("Asha");
		new Browser(this.mvc).register("Asha");
		this.browser.login("asha@example.com", "wrong password");

		// Proves that the refused sign-up was logged at all
		assertThat(output.toString().substring(start)).contains("users_email_unique")
			.doesNotContain("asha@example.com")
			.doesNotContain(Browser.PASSWORD)
			.doesNotContain("wrong password")
			.doesNotContain(this.browser.getAccessToken())
			.doesNotContain(this.browser.getRefreshToken());
	}

	@Test
	void sameNameAtTheSameMomentCreatesOneAccount() throws Exception {
		int people = 4;
		CyclicBarrier sameMoment = new CyclicBarrier(people);
		List<Integer> answers = new ArrayList<>();
		try (var threads = Executors.newFixedThreadPool(people)) {
			List<Future<Integer>> requests = new ArrayList<>();
			for (int i = 0; i < people; i++) {
				Browser person = new Browser(this.mvc);
				String email = "person" + i + "@example.com";
				requests.add(threads.submit(() -> {
					sameMoment.await();
					return person
						.signIn(REGISTER, Map.of("email", email, "username", "Asha", "password", Browser.PASSWORD))
						.getResponse()
						.getStatus();
				}));
			}
			for (Future<Integer> request : requests) {
				answers.add(request.get());
			}
		}

		assertThat(answers).containsExactlyInAnyOrder(201, 409, 409, 409);
		assertThat(countUsers()).isOne();
	}

	@Test
	void nobodyCanRegisterAsAdmin() {
		MvcTestResult result = this.browser.signIn(REGISTER, Map.of("email", "eve@example.com", "username", "Eve",
				"password", Browser.PASSWORD, "roles", List.of("ADMIN"), "role", "ADMIN", "status", "ACTIVE"));

		assertThat(result).bodyJson().extractingPath("$.user.roles").asArray().containsExactly("PLAYER");
		assertThat(this.browser.get("/api/v1/admin/questions")).hasStatus(HttpStatus.FORBIDDEN);
	}

	// Login

	@Test
	void emailCanBeWrittenInAnyCase() {
		this.browser.register("Asha");

		assertThat(new Browser(this.mvc).login("Asha@Example.COM", Browser.PASSWORD)).hasStatusOk();
	}

	@Test
	void unknownEmailAndWrongPasswordLookTheSame() {
		this.browser.register("Asha");
		Browser stranger = new Browser(this.mvc);

		MvcTestResult wrongPassword = stranger.login("asha@example.com", "wrong password");
		MvcTestResult unknownEmail = stranger.login("nobody@example.com", "wrong password");

		assertThat(wrongPassword).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(unknownEmail).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(Browser.text(unknownEmail)).isEqualTo(Browser.text(wrongPassword));
		assertThat(unknownEmail.getResponse().getHeaderNames())
			.containsExactlyInAnyOrderElementsOf(wrongPassword.getResponse().getHeaderNames());
	}

	@ParameterizedTest
	@ValueSource(strings = { " ", "correct horse battery ", "CORRECT HORSE BATTERY", "correct horse batter" })
	void almostRightPasswordIsWrong(String password) {
		this.browser.register("Asha");

		assertThat(new Browser(this.mvc).login("asha@example.com", password)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void veryLongPasswordIsJustWrong() {
		this.browser.register("Asha");

		assertThat(new Browser(this.mvc).login("asha@example.com", "x".repeat(100_000)))
			.hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void guessingIsStoppedAfterTenAttempts() {
		this.browser.register("Asha");
		Browser guesser = new Browser(this.mvc);
		for (int i = 0; i < 10; i++) {
			assertThat(guesser.login("asha@example.com", "wrong password " + i)).hasStatus(HttpStatus.UNAUTHORIZED);
		}

		// Now even the right password is refused, in any spelling of the email
		MvcTestResult stopped = guesser.login("ASHA@example.com", Browser.PASSWORD);
		assertThat(stopped).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(Integer.parseInt(stopped.getResponse().getHeader(HttpHeaders.RETRY_AFTER))).isBetween(1, 900);

		// The real Asha, somewhere else, is not locked out
		assertThat(new Browser(this.mvc).login("asha@example.com", Browser.PASSWORD)).hasStatusOk();
		this.clock.advance(Duration.ofMinutes(15));
		assertThat(guesser.login("asha@example.com", Browser.PASSWORD)).hasStatusOk();
	}

	@Test
	void blockedAccountCannotSignInOrStaySignedIn() {
		this.browser.register("Asha");
		this.jdbc.sql("update users set status = 'BLOCKED'").update();

		assertThat(this.browser.refresh()).hasStatus(HttpStatus.UNAUTHORIZED);
		Browser other = new Browser(this.mvc);
		assertThat(other.login("asha@example.com", Browser.PASSWORD)).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(other.login("asha@example.com", "wrong password")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	// Staying signed in

	@Test
	void accessTokenExpiresAfter15MinutesAndCanBeRenewed() {
		this.browser.register("Asha");
		this.clock.advance(Duration.ofMinutes(15).minusSeconds(5));
		assertThat(this.browser.get("/api/v1/users/me")).hasStatusOk();

		this.clock.advance(Duration.ofSeconds(10));
		assertThat(this.browser.get("/api/v1/users/me")).hasStatus(HttpStatus.UNAUTHORIZED)
			.hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);

		assertThat(this.browser.refresh()).hasStatusOk();
		assertThat(this.browser.get("/api/v1/users/me")).hasStatusOk();
	}

	@Test
	void signInEndsAfter14Days() {
		this.browser.register("Asha");
		this.clock.advance(Duration.ofDays(14).minusMinutes(1));
		assertThat(this.browser.refresh()).hasStatusOk();

		this.clock.advance(Duration.ofMinutes(2));
		MvcTestResult ended = this.browser.refresh();
		assertThat(ended).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(ended.getResponse().getCookie("refresh_token").getMaxAge()).isZero();
	}

	@Test
	void signingInAgainRemovesExpiredSignIns() {
		this.browser.register("Asha");
		this.clock.advance(Duration.ofDays(15));

		this.browser.login("asha@example.com", Browser.PASSWORD);

		assertThat(this.jdbc.sql("select count(*) from refresh_tokens").query(Integer.class).single()).isOne();
	}

	@Test
	void logoutEndsOnlyThisBrowser() {
		this.browser.register("Asha");
		Browser phone = new Browser(this.mvc);
		phone.login("asha@example.com", Browser.PASSWORD);

		MvcTestResult loggedOut = this.browser.logout();

		assertThat(loggedOut).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(loggedOut.getResponse().getCookie("refresh_token").getMaxAge()).isZero();
		// Even a copied cookie no longer works
		assertThat(this.browser.refresh()).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(phone.refresh()).hasStatusOk();
	}

	@Test
	void withoutCookieThereIsNoSession() {
		assertThat(this.browser.refresh()).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(this.browser.logout()).hasStatus(HttpStatus.NO_CONTENT);
	}

	private int countUsers() {
		return this.jdbc.sql("select count(*) from users").query(Integer.class).single();
	}

}
