package com.coderoyale.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ApplicationTest
class ProfileTest {

	private static final String ME = "/api/v1/users/me";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	private Browser asha;

	@BeforeEach
	void signIn() {
		this.asha = new Browser(this.mvc);
		this.asha.register("Asha");
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from users").update();
	}

	@Test
	void ownProfile() {
		MvcTestResult result = this.asha.get(ME);

		assertThat(result).hasStatusOk()
			.bodyJson()
			.extractingPath("$")
			.asMap()
			.containsOnlyKeys("username", "guest", "email", "displayName", "avatarKey", "bio", "roles", "memberSince")
			.containsEntry("username", "Asha")
			.containsEntry("guest", false)
			.containsEntry("email", "asha@example.com");
	}

	@Test
	void changesOnlyTheSentFields() {
		assertThat(change(Map.of("displayName", "  Asha 👩‍💻 R.  ", "bio", "Line 1\nLine 2 é ₹ 你好", "avatarKey",
				"crown")))
			.hasStatusOk();

		assertThat(change(Map.of("avatarKey", "gem"))).hasStatusOk();

		assertThat(this.asha.get(ME)).bodyJson()
			.extractingPath("$")
			.asMap()
			.containsEntry("displayName", "Asha 👩‍💻 R.")
			.containsEntry("bio", "Line 1\nLine 2 é ₹ 你好")
			.containsEntry("avatarKey", "gem");
	}

	@Test
	void emptyBioRemovesIt() {
		change(Map.of("bio", "Hello"));

		assertThat(change(Map.of("bio", ""))).hasStatusOk().bodyJson().extractingPath("$.bio").isNull();
	}

	@Test
	void usernameEmailAndRolesCannotBeChanged() {
		assertThat(change(Map.of("username", "Boss", "email", "boss@example.com", "roles", "ADMIN", "displayName",
				"New name")))
			.hasStatusOk();

		assertThat(this.asha.get(ME)).bodyJson()
			.extractingPath("$")
			.asMap()
			.containsEntry("username", "Asha")
			.containsEntry("email", "asha@example.com")
			.containsEntry("displayName", "New name");
		assertThat(this.asha.get("/api/v1/admin/questions")).hasStatus(HttpStatus.FORBIDDEN);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{ \"displayName\": \"\" }", "{ \"displayName\": \"   \" }", "{ \"displayName\": \"🙂\" }",
			"{ \"displayName\": \"a\\u0000b\" }", "{ \"displayName\": \"a\\nb\" }", "{ \"displayName\": \"a\\ud800b\" }",
			"{ \"displayName\": \"a\\u202eb\" }", "{ \"displayName\": \"12345678901234567890123456789012345678901\" }",
			"{ \"bio\": \"a\\u0000b\" }", "{ \"avatarKey\": \"dragon\" }", "{ \"avatarKey\": \"\" }" })
	void invalidValuesAreRefused(String json) {
		MvcTestResult result = change(json);

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.errors").asMap().hasSize(1);
		assertThat(this.asha.get(ME)).bodyJson().extractingPath("$.displayName").isEqualTo("Asha");
	}

	@Test
	void bioHasALimit() {
		assertThat(change(Map.of("bio", "🙂".repeat(300)))).hasStatusOk();
		assertThat(change(Map.of("bio", "x".repeat(301)))).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(change(Map.of("bio", "x".repeat(200_000)))).hasStatus(HttpStatus.BAD_REQUEST);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "not json", "[]", "{ \"displayName\": { \"a\": 1 } }", "{ \"displayName\": " })
	void brokenRequestsAreBadRequests(String json) {
		assertThat(change(json)).hasStatus(HttpStatus.BAD_REQUEST);
	}

	@Test
	void otherPlayersSeeOnlyThePublicPart() {
		change(Map.of("bio", "Hello"));
		Browser ben = new Browser(this.mvc);
		ben.register("Ben");

		assertThat(ben.get("/api/v1/players/aSHA")).hasStatusOk()
			.bodyJson()
			.extractingPath("$")
			.asMap()
			.containsOnlyKeys("username", "displayName", "avatarKey", "bio", "memberSince", "rating", "wins", "losses",
					"draws", "xp", "level", "rank", "bestStreak")
			.containsEntry("username", "Asha")
			.containsEntry("bio", "Hello");
	}

	@Test
	void unknownAndBlockedPlayersAreNotFound() {
		assertThat(this.asha.get("/api/v1/players/nobody")).hasStatus(HttpStatus.NOT_FOUND);

		new Browser(this.mvc).register("Ben");
		this.jdbc.sql("update users set status = 'BLOCKED' where username = 'Ben'").update();
		assertThat(this.asha.get("/api/v1/players/Ben")).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void everyNewPlayerGetsAnAvatar() {
		assertThat(this.asha.get(ME)).bodyJson()
			.extractingPath("$.avatarKey")
			.asString()
			.isIn("bolt", "crown", "shield", "flame", "star", "gem");
	}

	private MvcTestResult change(Object body) {
		return this.asha.send(HttpMethod.PATCH, ME, body);
	}

}
