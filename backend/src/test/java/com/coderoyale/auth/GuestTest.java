package com.coderoyale.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** People who try the game without an account, and how they get one later. */
@ApplicationTest
class GuestTest {

	private static final String GUEST = "/api/v1/auth/guest";

	private static final String ME = "/api/v1/users/me";

	private static final String SIGN_UP = "/api/v1/users/me/account";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	private Browser guest;

	@BeforeEach
	void openBrowser() {
		this.guest = new Browser(this.mvc);
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from users").update();
		this.clock.reset();
	}

	// ---- Playing without an account

	@Test
	void oneRequestIsEnough() {
		MvcTestResult result = this.guest.signIn(GUEST, null);

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.user.guest").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.user.email").isNull();
		assertThat(result).bodyJson().extractingPath("$.user.username").asString().matches("Guest-[A-Z2-9]{6}");
		assertThat(result).bodyJson().extractingPath("$.user.roles").asArray().containsExactly("PLAYER");
		assertThat(this.guest.get(ME)).hasStatusOk();
		assertThat(this.guest.refresh()).hasStatusOk();
		assertThat(this.guest.get(ME + "/progress")).hasStatusOk();
		assertThat(this.guest.get("/api/v1/admin/questions")).hasStatus(HttpStatus.FORBIDDEN);
	}

	@Test
	void everyGuestIsSomebodyElse() {
		for (int i = 0; i < 20; i++) {
			new Browser(this.mvc).signIn(GUEST, null);
		}

		List<String> names = this.jdbc.sql("select distinct username from users where kind = 'GUEST'")
			.query(String.class)
			.list();
		assertThat(names).hasSize(20);
		assertThat(String.join("", names).replace("Guest-", "").chars().distinct().count())
			.as("different signs in 20 names, of 31 that are possible")
			.isGreaterThan(20);
	}

	@Test
	void nobodySignsInToAGuestAccount() {
		String name = username(this.guest.signIn(GUEST, null));

		for (String email : List.of(name, name + "@example.com", "null", "")) {
			assertThat(new Browser(this.mvc).login(email, "").getResponse().getStatus()).isIn(400, 401);
			assertThat(new Browser(this.mvc).login(email, Browser.PASSWORD).getResponse().getStatus()).isIn(400, 401);
		}
	}

	@Test
	void guestsAndNewPlayersShareOneLimit() {
		for (int i = 0; i < 100; i++) {
			assertThat(this.guest.signIn(GUEST, null)).hasStatus(HttpStatus.CREATED);
		}

		assertThat(this.guest.signIn(GUEST, null)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(this.guest.register("Asha")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(signUp(this.guest, "Asha")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(new Browser(this.mvc).signIn(GUEST, null)).as("somebody else").hasStatus(HttpStatus.CREATED);
	}

	// ---- Getting a real account

	@Test
	void signingUpKeepsEverything() {
		String before = username(this.guest.signIn(GUEST, null));
		this.jdbc.sql("update user_statistics set xp_total = 310").update();

		MvcTestResult result = signUp(this.guest, "Asha");

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.guest").isEqualTo(false);
		assertThat(result).bodyJson().extractingPath("$.username").isEqualTo("Asha");
		assertThat(result).bodyJson().extractingPath("$.displayName").isEqualTo("Asha");
		assertThat(result).bodyJson().extractingPath("$.email").isEqualTo("asha@example.com");
		assertThat(Browser.text(result)).doesNotContainIgnoringCase("password");
		assertThat(this.guest.get(ME)).as("the same sign-in").hasStatusOk();
		assertThat(Browser.text(this.guest.get("/api/v1/players/Asha"))).contains("\"xp\":310");
		assertThat(this.guest.get("/api/v1/players/" + before)).hasStatus(HttpStatus.NOT_FOUND);

		Browser elsewhere = new Browser(this.mvc);
		assertThat(elsewhere.login("asha@example.com", Browser.PASSWORD)).hasStatusOk();
		assertThat(Browser.text(elsewhere.get(ME))).isEqualTo(Browser.text(this.guest.get(ME)));
		assertThat(this.jdbc.sql("select password_hash from users").query(String.class).single()).startsWith("$2a$12$");
	}

	@Test
	void chosenDisplayNameStays() {
		this.guest.signIn(GUEST, null);
		this.guest.send(HttpMethod.PATCH, ME, Map.of("displayName", "The Visitor"));

		assertThat(signUp(this.guest, "Asha")).bodyJson().extractingPath("$.displayName").isEqualTo("The Visitor");
	}

	@ParameterizedTest
	@CsvSource({ "ASHA@example.com, Somebody, email", "new@example.com, aSHA, username" })
	void takenNamesAreRefused(String email, String username, String field) {
		new Browser(this.mvc).register("Asha");
		String before = username(this.guest.signIn(GUEST, null));

		MvcTestResult result = this.guest.post(SIGN_UP,
				Map.of("email", email, "username", username, "password", Browser.PASSWORD));

		assertThat(result).hasStatus(HttpStatus.CONFLICT);
		assertThat(result).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys(field);
		assertThat(this.guest.get(ME)).bodyJson().extractingPath("$.username").isEqualTo(before);
		assertThat(this.guest.get(ME)).bodyJson().extractingPath("$.guest").isEqualTo(true);
	}

	@Test
	void sameRulesAsForEverybody() {
		this.guest.signIn(GUEST, null);

		MvcTestResult result = this.guest.post(SIGN_UP,
				Map.of("email", "asha", "username", "Guest-ABC234", "password", "short"));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson()
			.extractingPath("$.errors")
			.asMap()
			.containsOnlyKeys("email", "username", "password");
	}

	@Test
	void playersCannotChangeTheirAccountThisWay() {
		Browser asha = new Browser(this.mvc);
		asha.register("Asha");

		assertThat(signUp(asha, "Somebody")).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("You have an account already.");
		assertThat(asha.get(ME)).bodyJson().extractingPath("$.username").isEqualTo("Asha");
	}

	@Test
	void manyClicksCreateOneAccount() throws Exception {
		this.guest.signIn(GUEST, null);
		int clicks = 4;
		CyclicBarrier sameMoment = new CyclicBarrier(clicks);
		List<Integer> answers = new ArrayList<>();
		try (var threads = Executors.newFixedThreadPool(clicks)) {
			List<Future<Integer>> requests = new ArrayList<>();
			for (int i = 0; i < clicks; i++) {
				String name = "Asha" + i;
				requests.add(threads.submit(() -> {
					sameMoment.await();
					return signUp(this.guest, name).getResponse().getStatus();
				}));
			}
			for (Future<Integer> request : requests) {
				answers.add(request.get());
			}
		}

		assertThat(answers).containsExactlyInAnyOrder(200, 409, 409, 409);
	}

	private static MvcTestResult signUp(Browser browser, String username) {
		return browser.post(SIGN_UP, Map.of("email", username.toLowerCase() + "@example.com", "username", username,
				"password", Browser.PASSWORD));
	}

	private static String username(MvcTestResult result) {
		return JsonPath.read(Browser.text(result), "$.user.username");
	}

}
