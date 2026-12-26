package com.coderoyale.matchmaking;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Player;
import com.coderoyale.TestClock;
import com.coderoyale.battle.service.BattleTimer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@ApplicationTest
class RandomMatchTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private RedisConnectionFactory redis;

	@Autowired
	private TestClock clock;

	@Autowired
	private BattleTimer timer;

	@Autowired
	private ScheduledTaskHolder tasks;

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
		this.redis.getConnection().serverCommands().flushAll();
		this.clock.reset();
	}

	@Test
	void twoPlayersFindEachOther() {
		assertThat(this.asha.ask()).containsEntry("state", "NOT_WAITING");
		assertThat(this.asha.search("EASY")).containsEntry("state", "WAITING")
			.containsEntry("difficulty", "EASY")
			.containsEntry("ratingFrom", 900)
			.containsEntry("ratingTo", 1100)
			.containsEntry("battleId", null);

		Map<String, Object> found = this.ben.search("EASY");

		assertThat(found).containsEntry("state", "IN_BATTLE");
		assertThat(this.asha.ask()).containsEntry("state", "IN_BATTLE").containsEntry("battleId", found.get("battleId"));
		Map<String, Object> battle = json(this.asha.battle(found.get("battleId")));
		assertThat(battle).containsEntry("matchType", "RANDOM")
			.containsEntry("status", "READY_CHECK")
			.containsEntry("difficulty", "EASY")
			.containsEntry("inviteCode", null);
		assertThat(read(battle, "opponent.username")).isEqualTo("Ben");

		this.asha.ready(battle.get("id"));
		assertThat(json(this.ben.ready(battle.get("id")))).containsEntry("status", "COUNTDOWN");
	}

	@Test
	void differentDifficultiesDoNotMeet() {
		this.asha.search("EASY");

		assertThat(this.ben.search("HARD")).containsEntry("state", "WAITING");
		assertThat(this.ben.search("EASY")).containsEntry("state", "IN_BATTLE");
	}

	@Test
	void rangeGrowsWhileWaiting() {
		rate("Ben", 1200);
		this.asha.search("EASY");
		assertThat(this.ben.search("EASY")).containsEntry("state", "WAITING").containsEntry("ratingFrom", 1100);

		waitTogether(Duration.ofSeconds(5));
		assertThat(this.ben.ask()).containsEntry("state", "WAITING").containsEntry("ratingFrom", 1050);

		this.clock.advance(Duration.ofSeconds(5));
		assertThat(this.ben.ask()).containsEntry("state", "IN_BATTLE");
	}

	@Test
	void newcomersMeetWhoeverHasWaitedLong() {
		rate("Ben", 1200);
		this.asha.search("EASY");
		this.clock.advance(Duration.ofSeconds(8));
		this.asha.ask();
		this.clock.advance(Duration.ofSeconds(3));

		assertThat(this.ben.search("EASY")).containsEntry("state", "IN_BATTLE");
	}

	@Test
	void rangeStopsGrowingAt500() {
		rate("Ben", 1501);
		this.asha.search("EASY");
		this.ben.search("EASY");
		for (int i = 0; i < 12; i++) {
			waitTogether(Duration.ofSeconds(9));
		}

		assertThat(this.asha.ask()).containsEntry("state", "WAITING")
			.containsEntry("ratingFrom", 500)
			.containsEntry("ratingTo", 1500);
		Player chen = new Player(this.mvc, "Chen");
		rate("Chen", 1500);
		assertThat(read(json(chen.battle(chen.search("EASY").get("battleId"))), "opponent.username")).isEqualTo("Asha");
	}

	@Test
	void whoeverWaitsLongestIsFirst() {
		rate("Ben", 1101);
		this.asha.search("EASY");
		this.clock.advance(Duration.ofSeconds(1));
		assertThat(this.ben.search("EASY")).containsEntry("state", "WAITING");

		// Chen is closer to Ben, but Asha was here before
		Player chen = new Player(this.mvc, "Chen");
		rate("Chen", 1060);
		Object battle = chen.search("EASY").get("battleId");

		assertThat(read(json(chen.battle(battle)), "opponent.username")).isEqualTo("Asha");
		assertThat(this.ben.ask()).containsEntry("state", "WAITING");
	}

	@Test
	void closingThePageEndsTheSearch() {
		this.asha.search("EASY");
		this.clock.advance(Duration.ofSeconds(9));
		assertThat(this.asha.ask()).containsEntry("state", "WAITING");

		this.clock.advance(Duration.ofSeconds(10));

		assertThat(this.ben.search("EASY")).containsEntry("state", "WAITING");
		assertThat(this.asha.ask()).containsEntry("state", "NOT_WAITING");
		assertThat(this.ben.ask()).containsEntry("state", "WAITING");
	}

	@Test
	void stoppingLeavesTheLine() {
		this.asha.search("EASY");
		assertThat(this.asha.stop()).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(this.asha.stop()).hasStatus(HttpStatus.NO_CONTENT);

		assertThat(this.ben.search("EASY")).containsEntry("state", "WAITING");
		assertThat(this.asha.ask()).containsEntry("state", "NOT_WAITING");
	}

	@Test
	void startingAgainKeepsThePlaceUnlessTheDifficultyChanges() {
		Object since = this.asha.search("EASY").get("since");
		this.clock.advance(Duration.ofSeconds(6));

		assertThat(this.asha.search("EASY")).containsEntry("since", since).containsEntry("ratingTo", 1150);
		assertThat(this.asha.search("HARD")).doesNotContainEntry("since", since).containsEntry("ratingTo", 1100);
		assertThat(this.ben.search("EASY")).containsEntry("state", "WAITING");
	}

	@Test
	void whoeverWasReadyIsFirstInLineAgain() {
		Object since = this.ben.search("EASY").get("since");
		this.clock.advance(Duration.ofSeconds(5));
		Object battle = this.asha.search("EASY").get("battleId");
		this.ben.ready(battle);

		this.clock.advance(Duration.ofSeconds(14));
		this.timer.check();
		assertThat(this.ben.ask()).containsEntry("state", "IN_BATTLE");
		this.clock.advance(Duration.ofSeconds(1));
		assertThat(this.asha.ready(battle)).hasStatus(HttpStatus.CONFLICT);
		this.timer.check();

		assertThat(json(this.ben.battle(battle))).containsEntry("status", "CANCELLED");
		assertThat(this.ben.ask()).containsEntry("state", "WAITING")
			.containsEntry("since", since)
			.containsEntry("ratingTo", 1300);
		assertThat(this.asha.ask()).containsEntry("state", "NOT_WAITING");
		assertThat(new Player(this.mvc, "Chen").search("EASY")).containsEntry("state", "IN_BATTLE");
		assertThat(this.ben.ask()).containsEntry("state", "IN_BATTLE");
	}

	@Test
	void nobodyComesBackIfNobodyWasReady() {
		this.ben.search("EASY");
		this.asha.search("EASY");

		this.clock.advance(Duration.ofSeconds(15));
		this.timer.check();

		assertThat(this.ben.ask()).containsEntry("state", "NOT_WAITING");
		assertThat(this.asha.ask()).containsEntry("state", "NOT_WAITING");
	}

	@Test
	void decliningSendsOnlyTheOpponentBackToTheLine() {
		this.ben.search("EASY");
		Object battle = this.asha.search("EASY").get("battleId");

		this.asha.leave(battle);

		assertThat(this.ben.ask()).containsEntry("state", "WAITING");
		assertThat(this.asha.ask()).containsEntry("state", "NOT_WAITING");
	}

	@Test
	void afterStoppingAFailedMatchDoesNotBringThePlayerBack() {
		this.ben.search("EASY");
		Object battle = this.asha.search("EASY").get("battleId");
		this.ben.stop();

		this.asha.leave(battle);

		assertThat(this.ben.ask()).containsEntry("state", "NOT_WAITING");
	}

	@Test
	void lobbyAndSearchExcludeEachOther() {
		this.asha.search("EASY");
		Object lobby = this.asha.challenge("EASY").get("id");

		assertThat(this.ben.search("EASY")).containsEntry("state", "WAITING");
		assertThat(this.asha.tryToSearch("EASY")).hasStatus(HttpStatus.CONFLICT);
		assertThat(this.asha.ask()).containsEntry("state", "IN_BATTLE").containsEntry("battleId", lobby);
	}

	@Test
	void acceptingAChallengeEndsTheSearch() {
		Object code = this.asha.challenge("EASY").get("inviteCode");
		this.ben.search("EASY");
		this.ben.join(code);

		// Otherwise Chen would first be matched with Ben, and the database would have to refuse it
		assertThat(this.redis.getConnection().keyCommands().keys("matchmaking:player:*".getBytes())).isEmpty();
		assertThat(new Player(this.mvc, "Chen").search("EASY")).containsEntry("state", "WAITING");
	}

	@Test
	void searchingIsLimited() {
		for (int i = 0; i < 20; i++) {
			this.asha.search("EASY");
		}

		assertThat(this.asha.tryToSearch("EASY")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(this.asha.ask()).containsEntry("state", "WAITING");
	}

	@Test
	void difficultyWithoutQuestionsIsRefusedAtOnce() {
		this.jdbc.sql("update coding_questions set status = 'DRAFT' where difficulty = 'HARD'").update();
		try {
			assertThat(this.asha.tryToSearch("HARD")).hasStatus(HttpStatus.CONFLICT);
			assertThat(this.asha.tryToChallenge("HARD")).hasStatus(HttpStatus.CONFLICT);
		}
		finally {
			this.jdbc.sql("update coding_questions set status = 'PUBLISHED' where difficulty = 'HARD'").update();
		}
	}

	@Test
	void timerRunsByItself() {
		assertThat(this.tasks.getScheduledTasks()).filteredOn((task) -> task.toString().contains("BattleTimer.check"))
			.singleElement()
			.satisfies((task) -> assertThat(((IntervalTask) task.getTask()).getIntervalDuration())
				.isEqualTo(Duration.ofHours(1)));
	}

	/** Both pages stay open, so both players are still in the line afterwards. */
	private void waitTogether(Duration time) {
		this.clock.advance(time);
		this.asha.ask();
		this.ben.ask();
	}

	private void rate(String username, int rating) {
		this.jdbc.sql("""
				update user_statistics set rating = ? where user_id = (select id from users where username = ?)""")
			.params(rating, username)
			.update();
	}

}
