package com.coderoyale.matchmaking;

import static com.coderoyale.matchmaking.Player.json;
import static com.coderoyale.matchmaking.Player.read;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;
import com.coderoyale.battle.service.BattleTimer;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Asha challenges her friend Ben. */
@ApplicationTest
class ChallengeTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	@Autowired
	private BattleTimer timer;

	private Player asha;

	private Player ben;

	@BeforeEach
	void signIn() {
		this.asha = new Player(this.mvc, "Asha");
		this.ben = new Player(this.mvc, "Ben");
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from battles").update();
		this.jdbc.sql("delete from users").update();
		this.clock.reset();
	}

	@Test
	void fromTheLinkToTheCountdown() {
		Map<String, Object> lobby = this.asha.challenge("MEDIUM");
		assertThat(lobby).containsEntry("status", "LOBBY")
			.containsEntry("matchType", "FRIEND")
			.containsEntry("difficulty", "MEDIUM")
			.containsEntry("opponent", null);
		assertThat((String) lobby.get("inviteCode")).matches("[2-9A-HJKMNP-Z]{10}");
		assertThat(timeLeft(lobby, "expiresAt")).isEqualTo(Duration.ofMinutes(10));

		Map<String, Object> invitation = json(this.ben.look(lobby.get("inviteCode")));
		assertThat(invitation).containsEntry("battleId", null).containsEntry("difficulty", "MEDIUM");
		assertThat(read(invitation, "challenger.displayName")).isEqualTo("Asha");

		Map<String, Object> joined = json(this.ben.join(lobby.get("inviteCode")));
		assertThat(joined).containsEntry("id", lobby.get("id")).containsEntry("status", "READY_CHECK");
		assertThat(read(joined, "you.username")).isEqualTo("Ben");
		assertThat(read(joined, "opponent.username")).isEqualTo("Asha");
		assertThat(timeLeft(joined, "expiresAt")).isEqualTo(Duration.ofMinutes(5));

		Map<String, Object> oneReady = json(this.asha.ready(lobby.get("id")));
		assertThat(oneReady).containsEntry("status", "READY_CHECK").containsEntry("startsAt", null);
		assertThat(read(oneReady, "you.state")).isEqualTo("READY");
		assertThat(read(oneReady, "opponent.state")).isEqualTo("JOINED");

		Map<String, Object> countdown = json(this.ben.ready(lobby.get("id")));
		assertThat(countdown).containsEntry("status", "COUNTDOWN").containsEntry("expiresAt", null);
		assertThat(timeLeft(countdown, "startsAt")).isEqualTo(Duration.ofSeconds(5));
		assertThat(json(this.asha.battle(lobby.get("id")))).containsEntry("status", "COUNTDOWN")
			.containsEntry("startsAt", countdown.get("startsAt"));
	}

	@Test
	void serverChoosesTheQuestionAndTheEndButNamesNeither() {
		Object id = startCountdown();

		Map<String, Object> saved = this.jdbc.sql("""
				select question.difficulty as difficulty, question.slug as slug,
					battle.deadline_at - battle.starts_at = question.battle_seconds * interval '1 second' as fair
				from battles battle join coding_questions question on question.id = battle.question_id""")
			.query()
			.singleRow();
		assertThat(saved).containsEntry("difficulty", "MEDIUM").containsEntry("fair", true);
		assertThat(Browser.text(this.asha.battle(id)) + Browser.text(this.asha.current()))
			.doesNotContain(saved.get("slug").toString(), "question", "deadline");
	}

	@Test
	void battleShowsOnlyWhatAnOpponentMayKnow() {
		Map<String, Object> battle = json(this.ben.join(this.asha.challenge("EASY").get("inviteCode")));

		assertThat(battle).containsOnlyKeys("id", "matchType", "status", "difficulty", "inviteCode", "expiresAt",
				"startsAt", "serverTime", "you", "opponent");
		for (String player : List.of("you", "opponent")) {
			assertThat(battle).extractingByKey(player)
				.asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
				.containsOnlyKeys("username", "displayName", "avatarKey", "rating", "state")
				.containsEntry("rating", 1000);
		}
	}

	@Test
	void inviteCodeCanBeTypedByHand() {
		String code = (String) this.asha.challenge("EASY").get("inviteCode");

		assertThat(this.ben.look(code.toLowerCase())).hasStatusOk();
		assertThat(this.ben.join(code.toLowerCase())).hasStatusOk();
	}

	@Test
	void joiningAgainChangesNothing() {
		Map<String, Object> lobby = this.asha.challenge("EASY");
		Object code = lobby.get("inviteCode");

		// The link opens Asha's own lobby. She must not become her own opponent.
		assertThat(json(this.asha.join(code))).containsEntry("status", "LOBBY").containsEntry("opponent", null);
		assertThat(json(this.asha.look(code))).containsEntry("battleId", lobby.get("id"));

		this.ben.join(code);
		this.ben.ready(lobby.get("id"));
		Map<String, Object> again = json(this.ben.join(code));
		assertThat(again).containsEntry("status", "READY_CHECK");
		assertThat(read(again, "you.state")).isEqualTo("READY");
		assertThat(json(this.ben.look(code))).containsEntry("battleId", lobby.get("id"));
	}

	@Test
	void thirdPlayerIsTooLate() {
		Map<String, Object> lobby = this.asha.challenge("EASY");
		this.ben.join(lobby.get("inviteCode"));
		Player chen = new Player(this.mvc, "Chen");

		assertThat(chen.look(lobby.get("inviteCode"))).hasStatus(HttpStatus.CONFLICT);
		assertThat(chen.join(lobby.get("inviteCode"))).hasStatus(HttpStatus.CONFLICT);
		assertThat(json(this.asha.battle(lobby.get("id")))).extractingByKey("opponent")
			.hasFieldOrPropertyWithValue("username", "Ben");
	}

	@Test
	void battlesOfOthersLookLikeUnknownOnes() {
		Object id = this.asha.challenge("EASY").get("id");
		String unknown = Browser.text(this.ben.battle("00000000-0000-0000-0000-000000000000"));

		for (var answer : List.of(this.ben.battle(id), this.ben.ready(id), this.ben.leave(id))) {
			assertThat(answer).hasStatus(HttpStatus.NOT_FOUND);
			assertThat(Browser.text(answer)).contains("There is no battle at this address.");
		}
		assertThat(unknown).contains("There is no battle at this address.");
		assertThat(json(this.asha.battle(id))).containsEntry("status", "LOBBY");
	}

	@Test
	void onlyOneLobbyAtATime() {
		Object first = this.asha.challenge("EASY").get("id");
		Object bensCode = this.ben.challenge("EASY").get("inviteCode");

		assertThat(this.asha.tryToChallenge("HARD")).hasStatus(HttpStatus.CONFLICT);
		assertThat(this.asha.join(bensCode)).hasStatus(HttpStatus.CONFLICT);
		assertThat(json(this.asha.current())).containsEntry("id", first);

		assertThat(this.asha.leave(first)).hasStatusOk();
		assertThat(this.asha.current()).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(this.asha.join(bensCode)).hasStatusOk();
	}

	@Test
	void leavingClosesTheLobbyForBoth() {
		Map<String, Object> lobby = this.asha.challenge("EASY");
		this.ben.join(lobby.get("inviteCode"));
		this.asha.ready(lobby.get("id"));

		this.ben.leave(lobby.get("id"));

		Map<String, Object> closed = json(this.asha.battle(lobby.get("id")));
		assertThat(closed).containsEntry("status", "CANCELLED");
		assertThat(read(closed, "opponent.state")).isEqualTo("LEFT");
		assertThat(this.asha.current()).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(this.ben.current()).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(this.asha.ready(lobby.get("id"))).hasStatus(HttpStatus.CONFLICT);
		assertThat(this.asha.leave(lobby.get("id"))).hasStatusOk();
		assertThat(new Player(this.mvc, "Chen").join(lobby.get("inviteCode"))).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void nobodyIsReadyBeforeTheFriendIsThere() {
		Object id = this.asha.challenge("EASY").get("id");

		assertThat(this.asha.ready(id)).hasStatus(HttpStatus.CONFLICT);
		assertThat(json(this.asha.battle(id))).containsEntry("status", "LOBBY");
	}

	@Test
	void lobbyClosesAfterTenMinutes() {
		Map<String, Object> lobby = this.asha.challenge("EASY");

		this.clock.advance(Duration.ofMinutes(10).minusSeconds(5));
		this.timer.check();
		assertThat(this.ben.look(lobby.get("inviteCode"))).hasStatusOk();

		// Too late counts from the exact time, even if the timer has not looked yet
		this.clock.advance(Duration.ofSeconds(5));
		assertThat(this.ben.look(lobby.get("inviteCode"))).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.ben.join(lobby.get("inviteCode"))).hasStatus(HttpStatus.NOT_FOUND);
		this.timer.check();
		assertThat(json(this.asha.battle(lobby.get("id")))).containsEntry("status", "CANCELLED");
		assertThat(this.asha.tryToChallenge("EASY")).hasStatus(HttpStatus.CREATED);
	}

	@Test
	void friendsHaveFiveMinutesToGetReady() {
		Map<String, Object> lobby = this.asha.challenge("EASY");
		this.clock.advance(Duration.ofMinutes(9));
		this.ben.join(lobby.get("inviteCode"));
		this.ben.ready(lobby.get("id"));

		this.clock.advance(Duration.ofMinutes(4));
		this.timer.check();
		assertThat(json(this.ben.battle(lobby.get("id")))).containsEntry("status", "READY_CHECK");

		this.clock.advance(Duration.ofMinutes(1));
		assertThat(this.asha.ready(lobby.get("id"))).hasStatus(HttpStatus.CONFLICT);
		this.timer.check();
		assertThat(json(this.ben.battle(lobby.get("id")))).containsEntry("status", "CANCELLED");
		assertThat(this.ben.current()).hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	void countdownCannotBeStopped() {
		Object id = startCountdown();

		assertThat(this.asha.leave(id)).hasStatus(HttpStatus.CONFLICT);
		assertThat(json(this.asha.ready(id))).containsEntry("status", "COUNTDOWN");
		this.timer.check();
		assertThat(json(this.asha.battle(id))).containsEntry("status", "COUNTDOWN");
		assertThat(this.asha.tryToChallenge("EASY")).hasStatus(HttpStatus.CONFLICT);
	}

	/** Phase 8 replaces this with the start of the battle. */
	@Test
	void untilPhase8TheBattleEndsAtItsStart() {
		Object id = startCountdown();

		this.clock.advance(Duration.ofSeconds(5));
		this.timer.check();

		assertThat(json(this.asha.battle(id))).containsEntry("status", "CANCELLED");
		assertThat(this.asha.tryToChallenge("EASY")).hasStatus(HttpStatus.CREATED);
	}

	@Test
	void guessingCodesIsLimited() {
		Object code = this.asha.challenge("EASY").get("inviteCode");
		for (int i = 0; i < 30; i++) {
			assertThat(this.ben.look(code)).hasStatusOk();
		}

		for (int i = 0; i < 20; i++) {
			assertThat(this.ben.look("WRONG" + i)).hasStatus(HttpStatus.NOT_FOUND);
		}
		assertThat(this.ben.join("WRONG")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(this.ben.look(code)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(this.asha.look(code)).hasStatusOk();
	}

	@Test
	void openingLobbiesIsLimited() {
		for (int i = 0; i < 10; i++) {
			this.asha.leave(this.asha.challenge("EASY").get("id"));
		}

		assertThat(this.asha.tryToChallenge("EASY")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
	}

	@Test
	void blockedPlayersCannotStartBattlesWithAnOldToken() {
		Object code = this.asha.challenge("EASY").get("inviteCode");
		this.jdbc.sql("update users set status = 'BLOCKED' where username = 'Ben'").update();

		assertThat(this.ben.tryToChallenge("EASY")).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.ben.join(code)).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.ben.tryToSearch("EASY")).hasStatus(HttpStatus.FORBIDDEN);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{ \"difficulty\": null }", "{ \"difficulty\": \"IMPOSSIBLE\" }",
			"{ \"difficulty\": 1 }", "[]", "" })
	void difficultyIsNeeded(String json) {
		assertThat(this.asha.post("/api/v1/battles/challenges", json)).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.asha.post("/api/v1/matchmaking/queue", json)).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.asha.current()).hasStatus(HttpStatus.NO_CONTENT);
	}

	/** Asha and Ben are both ready. Returns the battle. */
	private Object startCountdown() {
		Map<String, Object> lobby = this.asha.challenge("MEDIUM");
		this.ben.join(lobby.get("inviteCode"));
		this.asha.ready(lobby.get("id"));
		this.ben.ready(lobby.get("id"));
		return lobby.get("id");
	}

	/** Rounded to seconds, because the server is not infinitely fast. */
	private static Duration timeLeft(Map<String, Object> battle, String until) {
		Duration left = Duration.between(Instant.parse((String) battle.get("serverTime")),
				Instant.parse((String) battle.get(until)));
		return Duration.ofSeconds(Math.round(left.toMillis() / 1000.0));
	}

}
