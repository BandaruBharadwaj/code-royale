package com.coderoyale.battle;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static com.coderoyale.submission.EchoQuestion.RIGHT;
import static com.coderoyale.submission.EchoQuestion.WRONG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import com.coderoyale.Browser;
import com.coderoyale.Player;

import com.jayway.jsonpath.JsonPath;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Who wins, and what the players get for it. The clock stands still, so all points are exact: in
 * a battle of ten minutes, the time bonus loses one point every five seconds.
 */
class BattleResultTest extends BattleTest {

	private static final String BROKEN = "class Solution { int x = ; }";

	/** Correct, but it needs three times as long as our own solution. */
	private static final String SLOW = RIGHT + "// slow";

	@BeforeEach
	void begin() {
		this.clock.stop();
		this.jdbc.sql("update battles set starts_at = ?, deadline_at = ? where id = ?::uuid")
			.params(Timestamp.from(this.clock.instant().plus(COUNTDOWN)),
					Timestamp.from(this.clock.instant().plus(COUNTDOWN).plus(Duration.ofMinutes(10))), this.id)
			.update();
		start();
		slowCode();
	}

	private void slowCode() {
		this.sandbox.setTimes("slow", 300, 300, 300, 300, 300, 300);
	}

	// ---- The winner

	@Test
	void perfectSolutionWinsAtOnce() {
		this.clock.advance(Duration.ofMinutes(1));

		submit(this.asha, RIGHT);

		Map<String, Object> ashas = json(this.asha.battle(this.id));
		assertThat(ashas).containsEntry("status", "COMPLETED");
		assertThat(time(ashas, "endedAt")).isEqualTo(time(ashas, "startsAt").plusSeconds(60));
		assertResult(ashas, "WIN", "CLINCHED", 100);
		assertPoints(ashas, "you", 988, 800, 108, 80, 1000, 1016);
		assertPoints(ashas, "opponent", 0, 0, 0, 0, 1000, 984);
		Map<String, Object> bens = json(this.ben.battle(this.id));
		assertResult(bens, "LOSS", "CLINCHED", 0);
		assertPoints(bens, "you", 0, 0, 0, 0, 1000, 984);
		assertPoints(bens, "opponent", 988, 800, 108, 80, 1000, 1016);
		assertRecord("Asha", 1016, 1, 0, 0, 100);
		assertRecord("Ben", 984, 0, 1, 0, 0);
	}

	@Test
	void slowSolutionCanStillBeBeaten() {
		this.clock.advance(Duration.ofMinutes(1));
		Map<String, Object> battle = submit(this.asha, SLOW);

		// Asha has 800 + 108 + 50 = 958. Perfect code gets more until 79 of the 120 points are left.
		assertThat(battle).containsEntry("status", "IN_PROGRESS").containsEntry("result", null);
		assertThat(time(battle, "clinchedAt")).isEqualTo(time(battle, "startsAt").plusSeconds(205).plusNanos(1000));
		assertThat(json(this.ben.battle(this.id))).containsEntry("clinchedAt", battle.get("clinchedAt"));

		this.clock.advance(Duration.ofSeconds(145));
		submit(this.ben, RIGHT);

		Map<String, Object> bens = json(this.ben.battle(this.id));
		assertResult(bens, "WIN", "CLINCHED", 100);
		assertPoints(bens, "you", 959, 800, 79, 80, 1000, 1016);
		assertPoints(bens, "opponent", 958, 800, 108, 50, 1000, 984);
		assertThat(battleXp(json(this.asha.battle(this.id)))).as("Asha has solved it too").isEqualTo(60);
	}

	@Test
	void battleEndsAsSoonAsNobodyCanCatchUp() {
		this.clock.advance(Duration.ofMinutes(1));
		submit(this.asha, SLOW);
		this.clock.advance(Duration.ofSeconds(145));
		this.timer.check();
		assertThat(status()).isEqualTo("IN_PROGRESS");

		this.clock.advance(Duration.ofNanos(1000));
		assertThat(this.ben.submit(this.id, RIGHT)).as("one moment too late").hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("This battle is over.");

		this.timer.check();
		Map<String, Object> over = json(this.asha.battle(this.id));
		assertResult(over, "WIN", "CLINCHED", 100);
		assertThat(over.get("endedAt")).isEqualTo(over.get("clinchedAt"));
	}

	/** Without this, the battle would go on until somebody opens the page. */
	@Test
	void timerNoticesTheEarlyEnd() {
		submit(this.asha, SLOW);
		this.clock.advance(Duration.ofMinutes(5));

		this.timer.check();

		assertThat(status()).isEqualTo("COMPLETED");
		assertThat(count("select count(*) from battles where ended_at = clinched_at")).isOne();
	}

	@Test
	void everyMistakeOfTheOpponentBringsTheEndCloser() {
		this.clock.advance(Duration.ofMinutes(1));
		Map<String, Object> before = submit(this.asha, SLOW);
		this.clock.advance(PAUSE);

		Map<String, Object> after = submit(this.ben, WRONG);

		// 10 points less are worth 50 seconds
		assertThat(time(after, "clinchedAt")).isEqualTo(time(before, "clinchedAt").minusSeconds(50));
		this.clock.advance(PAUSE);
		submit(this.ben, WRONG + "// 2");
		this.clock.advance(PAUSE);
		assertThat(submit(this.ben, WRONG + "// 3")).containsEntry("status", "COMPLETED");
		assertThat(count("select count(*) from battles where ended_at = starts_at + interval '90 seconds'")).isOne();
	}

	/** Asha's first code waits for the sandbox and turns out to be wrong only after she has solved the question. */
	@Test
	void olderCodeOfTheLeaderHasToBeCheckedFirst() {
		this.sandbox.setBroken(true);
		this.asha.submit(this.id, WRONG + "// first");
		Awaitility.await().until(() -> this.sandbox.getPrograms().size() >= 2);
		this.sandbox.hold("// first");
		this.sandbox.setBroken(false);
		this.clock.advance(PAUSE);
		assertThat(submit(this.asha, SLOW)).as("nobody knows yet when it is safe")
			.containsEntry("status", "IN_PROGRESS")
			.containsEntry("clinchedAt", null);

		this.sandbox.open();

		// 958 points, because the mistake costs 10. Ben can beat that until 205 seconds after the start
		Map<String, Object> safe = waitFor(this.asha, (battle) -> battle.get("clinchedAt") != null);
		assertThat(time(safe, "clinchedAt")).isCloseTo(time(safe, "startsAt").plusSeconds(205),
				within(1, ChronoUnit.MILLIS));
	}

	@Test
	void whoeverWasFirstWinsWithEqualPoints() {
		this.clock.advance(Duration.ofSeconds(61));
		submit(this.asha, SLOW);
		this.clock.advance(Duration.ofSeconds(2));

		submit(this.ben, SLOW);

		Map<String, Object> over = json(this.ben.battle(this.id));
		assertResult(over, "LOSS", "CLINCHED", 60);
		assertPoints(over, "you", 957, 800, 107, 50, 1000, 984);
		assertPoints(over, "opponent", 957, 800, 107, 50, 1000, 1016);
	}

	/** Ben was first, but the sandbox is still working on his code when Asha's is finished. */
	@Test
	void codeThatArrivedEarlierIsJudgedFirst() {
		this.sandbox.hold("late");
		this.ben.submit(this.id, RIGHT + "// late");
		this.clock.advance(Duration.ofSeconds(30));
		assertThat(submit(this.asha, RIGHT)).as("nobody knows yet").containsEntry("status", "EVALUATING")
			.containsEntry("result", null);

		this.sandbox.open();

		assertResult(waitFor(this.ben, (battle) -> battle.get("status").equals("COMPLETED")), "WIN", "CLINCHED", 100);
	}

	@Test
	void withoutASolutionTheMostTestsWinAtTheDeadline() {
		submit(this.asha, BROKEN);
		submit(this.ben, WRONG);
		assertThat(json(this.ben.battle(this.id))).containsEntry("clinchedAt", null);
		this.clock.advance(Duration.ofMinutes(10));

		this.timer.check();

		Map<String, Object> over = json(this.ben.battle(this.id));
		assertThat(over.get("endedAt")).isEqualTo(over.get("deadlineAt"));
		assertResult(over, "WIN", "DEADLINE", 100);
		assertPoints(over, "you", 160, 160, 0, 0, 1000, 1016);
		assertResult(json(this.asha.battle(this.id)), "LOSS", "DEADLINE", 0);
	}

	@Test
	void loserWithSomeTestsGetsSomeXp() {
		submit(this.asha, WRONG);
		submit(this.ben, RIGHT);

		assertResult(json(this.asha.battle(this.id)), "LOSS", "CLINCHED", 25);
		assertRecord("Asha", 984, 0, 1, 0, 25);
	}

	@Test
	void equalPointsWithoutASolutionAreADraw() {
		submit(this.asha, WRONG);
		this.clock.advance(PAUSE);
		submit(this.ben, WRONG);
		this.clock.advance(Duration.ofMinutes(10));
		this.timer.check();

		for (Player player : List.of(this.asha, this.ben)) {
			Map<String, Object> over = json(player.battle(this.id));
			assertResult(over, "DRAW", "DEADLINE", 60);
			assertPoints(over, "you", 160, 160, 0, 0, 1000, 1000);
		}
		assertRecord("Asha", 1000, 0, 0, 1, 60);
		assertRecord("Ben", 1000, 0, 0, 1, 60);
	}

	@Test
	void whoeverDoesNothingGetsNothing() {
		this.clock.advance(Duration.ofMinutes(10));
		this.timer.check();

		assertResult(json(this.asha.battle(this.id)), "DRAW", "DEADLINE", 0);
		assertRecord("Asha", 1000, 0, 0, 1, 0);
		assertThat(count("select count(*) from xp_transactions where source_type = 'BATTLE'")).isZero();
	}

	@Test
	void whoeverSurrendersLosesEvenWithMorePoints() {
		submit(this.asha, SLOW);

		Map<String, Object> over = json(this.asha.surrender(this.id));

		assertResult(over, "LOSS", "SURRENDER", 60);
		assertThat(read(over, "result.you.total")).isEqualTo(970);
		assertResult(json(this.ben.battle(this.id)), "WIN", "SURRENDER", 100);
	}

	@Test
	void battleEndsWhenBothHaveUsedAllSubmissions() {
		for (int i = 1; i <= 20; i++) {
			assertThat(submit(this.asha, "x" + i)).containsEntry("status", "IN_PROGRESS");
			Map<String, Object> battle = submit(this.ben, "y" + i);
			assertThat(battle).containsEntry("status", (i < 20) ? "IN_PROGRESS" : "COMPLETED");
			this.clock.advance(PAUSE);
		}

		assertResult(json(this.asha.battle(this.id)), "DRAW", "CLINCHED", 0);
	}

	/** Ben's solution gets only 50 seconds worth of points, but Asha has nothing left to send. */
	@Test
	void leaderNeedNotWaitForSomebodyWithoutSubmissions() {
		for (int i = 1; i <= 20; i++) {
			submit(this.asha, "x" + i);
			this.clock.advance(PAUSE);
		}
		this.clock.advance(Duration.ofMinutes(5));

		assertThat(submit(this.ben, SLOW)).containsEntry("status", "COMPLETED");
		assertThat(read(json(this.ben.battle(this.id)), "result.you.total")).isEqualTo(870);
	}

	@Test
	void battleWithoutASandboxChangesNothing() {
		this.sandbox.setBroken(true);
		this.asha.submit(this.id, RIGHT);
		this.clock.advance(Duration.ofMinutes(13));
		this.timer.check();

		assertThat(json(this.asha.battle(this.id))).containsEntry("status", "VOID").containsEntry("result", null);
		assertThat(count("select count(*) from battle_results")).isZero();
		assertRecord("Asha", 1000, 0, 0, 0, 0);
	}

	// ---- Computing time

	@ParameterizedTest(name = "{0}, then {1}, then {2} ms: {3} points and {4} programs")
	@CsvSource({ "200, 1, 1, 80, 1", "900, 150, 1, 80, 2", "900, 500, 200, 80, 3", "900, 390, 410, 50, 3",
			"900, 850, 790, 20, 3", "900, 801, 5000, 0, 3" })
	void slowSolutionIsMeasuredAgain(int first, int second, int third, int points, int programs) {
		this.sandbox.setTimes("measured", first, second, third);
		this.sandbox.getPrograms().clear();

		submit(this.asha, RIGHT + "// measured");

		assertThat(this.sandbox.getPrograms()).hasSize(programs);
		this.asha.surrender(this.id);
		assertThat(read(json(this.asha.battle(this.id)), "result.you.efficiency")).isEqualTo(points);
	}

	@Test
	void wrongCodeIsNotMeasuredAgain() {
		this.sandbox.setTimes("measured", 900, 900, 900);

		submit(this.asha, WRONG + "// measured");

		assertThat(this.sandbox.getPrograms()).hasSize(1);
	}

	/** The verdict is known, so a failure while measuring again must not take it away. */
	@Test
	void sandboxThatFailsWhileMeasuringAgainCostsNothing() {
		this.sandbox.setTimes("measured", 300);
		this.sandbox.failAfter(1);

		submit(this.asha, RIGHT + "// measured");

		Map<String, Object> battle = json(this.asha.battle(this.id));
		assertThat(read(battle, "work.lastSubmission.status")).isEqualTo("ACCEPTED");
		assertThat(read(battle, "work.lastSubmission.runtimeMs")).isEqualTo(300);
	}

	// ---- Rating and XP

	@Test
	void beatingAStrongerPlayerIsWorthMore() {
		this.jdbc.sql("""
				update user_statistics set rating = 1400
				where user_id = (select id from users where username = 'Ben')""").update();

		submit(this.asha, RIGHT);

		Map<String, Object> over = json(this.asha.battle(this.id));
		assertPoints(over, "you", 1000, 800, 120, 80, 1000, 1029);
		assertThat(read(over, "result.opponent.ratingAfter")).isEqualTo(1371);
	}

	@Test
	void ratingNeverFallsBelowZero() {
		this.jdbc.sql("update user_statistics set rating = 5").update();

		submit(this.asha, RIGHT);

		assertRecord("Ben", 0, 0, 1, 0, 0);
		assertRecord("Asha", 21, 1, 0, 0, 100);
	}

	@Test
	void onlyThreeBattlesADayCountAgainstTheSamePlayer() {
		for (int i = 0; i < 3; i++) {
			assertThat(this.ben.surrender(this.id)).hasStatusOk();
			again(this.asha, this.ben);
		}
		int rating = rating("Asha");

		this.ben.surrender(this.id);

		Map<String, Object> fourth = json(this.asha.battle(this.id));
		assertResult(fourth, "WIN", "SURRENDER", 0);
		assertThat(read(fourth, "result.you.ratingBefore")).isNull();
		assertThat(read(fourth, "result.you.ratingAfter")).isNull();
		assertRecord("Asha", rating, 3, 0, 0, 300);
		// Another opponent is something else
		again(this.asha, new Player(this.mvc, "Chen"));
		this.asha.surrender(this.id);
		assertThat(read(json(this.asha.battle(this.id)), "result.you.ratingBefore")).isEqualTo(rating);
		// The fourth battle did not count, so tomorrow there are three again
		this.clock.advance(Duration.ofHours(24));
		this.asha.refresh();
		this.ben.refresh();
		again(this.ben, this.asha);
		this.ben.surrender(this.id);
		assertThat(battleXp(json(this.asha.battle(this.id)))).isEqualTo(100);
	}

	@Test
	void playersOfABattleSeeEachOthersRecord() {
		submit(this.asha, RIGHT);

		assertThat(Browser.text(this.ben.get("/api/v1/players/Asha"))).contains("\"rating\":1016", "\"wins\":1",
				"\"xp\":310", "\"level\":3", "\"rank\":\"ROOKIE_CODER\"");
	}

	/** Such battles took place before there were points. */
	@Test
	void battleWithoutAResultCanStillBeShown() {
		this.asha.surrender(this.id);
		this.jdbc.sql("delete from battle_results").update();

		assertThat(json(this.asha.battle(this.id))).containsEntry("status", "COMPLETED").containsEntry("result", null);
	}

	/** Our own solution may be measured again at any time. That must not change the points of a running battle. */
	@Test
	void newMeasurementCountsOnlyForLaterBattles() {
		this.jdbc.sql("update coding_questions set reference_time_ms = 1000 where slug = 'test-echo'").update();

		submit(this.asha, SLOW);
		this.ben.surrender(this.id);

		assertThat(read(json(this.asha.battle(this.id)), "result.you.efficiency")).isEqualTo(50);
	}

	@Test
	void questionWithoutAMeasuredTimeCostsNoPoints() {
		this.jdbc.sql("update battles set reference_time_ms = null").update();

		submit(this.asha, SLOW);

		assertThat(read(json(this.asha.battle(this.id)), "result.you.efficiency")).isEqualTo(80);
	}

	// ---- Exactly once

	@RepeatedTest(5)
	void manyRequestsDecideTheBattleOnce() throws Exception {
		submit(this.asha, WRONG);
		this.clock.advance(Duration.ofMinutes(10));
		List<Callable<Object>> requests = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			requests.add(() -> this.asha.battle(this.id));
			requests.add(() -> this.ben.battle(this.id));
			requests.add(() -> {
				this.timer.check();
				return null;
			});
		}

		atTheSameMoment(requests);

		assertThat(status()).isEqualTo("COMPLETED");
		assertThat(count("select count(*) from battle_results")).isOne();
		assertThat(count("select count(*) from xp_transactions where source_type = 'BATTLE'")).isOne();
		assertThat(count("select sum(xp_total) from user_statistics"))
			.isEqualTo(count("select sum(amount) from xp_transactions"));
		assertThat(count("select count(*) from notifications")).as("one for each player").isEqualTo(2);
		assertRecord("Asha", 1016, 1, 0, 0, 100);
		assertRecord("Ben", 984, 0, 1, 0, 0);
	}

	@RepeatedTest(5)
	void twoSolutionsAtTheSameMoment() throws Exception {
		atTheSameMoment(List.of(() -> this.asha.submit(this.id, RIGHT), () -> this.ben.submit(this.id, RIGHT)));

		Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> {
			this.timer.check();
			return status().equals("COMPLETED");
		});
		assertThat(count("select count(*) from battle_results")).isOne();
		assertThat(count("select sum(rating) from user_statistics")).isEqualTo(2000);
		assertThat(count("select sum(xp_total) from user_statistics"))
			.isEqualTo(count("select sum(amount) from xp_transactions"));
	}

	// ---- Rematch

	@Test
	void bothMeetAgainInTheSameLobby() {
		this.ben.surrender(this.id);
		int revision = revision();
		assertThat(json(this.asha.battle(this.id))).containsEntry("rematchOffered", false);

		Map<String, Object> lobby = json(this.ben.rematch(this.id));

		assertThat(lobby).containsEntry("status", "LOBBY")
			.containsEntry("matchType", "FRIEND")
			.containsEntry("difficulty", "EASY");
		assertThat(json(this.asha.battle(this.id))).containsEntry("rematchOffered", true);
		assertThat(json(this.ben.battle(this.id))).as("Ben knows that").containsEntry("rematchOffered", false);
		assertThat(revision()).isGreaterThan(revision);
		assertThat(json(this.ben.rematch(this.id))).as("a second click").containsEntry("id", lobby.get("id"));
		Map<String, Object> together = json(this.asha.rematch(this.id));
		assertThat(together).containsEntry("id", lobby.get("id")).containsEntry("status", "READY_CHECK");
		assertThat(json(this.asha.rematch(this.id))).containsEntry("id", lobby.get("id"));
		assertThat(json(this.asha.battle(this.id))).containsEntry("rematchOffered", false);
	}

	@Test
	void closedLobbyIsNoRematch() {
		this.ben.surrender(this.id);
		Map<String, Object> first = json(this.ben.rematch(this.id));
		this.ben.leave(first.get("id"));
		assertThat(json(this.asha.battle(this.id))).containsEntry("rematchOffered", false);

		Map<String, Object> second = json(this.asha.rematch(this.id));

		assertThat(second).containsEntry("status", "LOBBY");
		assertThat(second.get("id")).isNotEqualTo(first.get("id"));
		this.clock.advance(Duration.ofMinutes(10));
		assertThat(json(this.ben.battle(this.id))).as("nobody waits any more").containsEntry("rematchOffered", false);
	}

	@Test
	void rematchHasRules() {
		assertThat(this.asha.rematch(this.id)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("This battle is not over yet.");
		this.ben.surrender(this.id);
		Player chen = new Player(this.mvc, "Chen");

		assertThat(chen.rematch(this.id)).hasStatus(HttpStatus.NOT_FOUND);
		this.asha.challenge("EASY");
		assertThat(this.asha.rematch(this.id)).as("Asha is in another lobby").hasStatus(HttpStatus.CONFLICT);
		assertThat(json(this.ben.battle(this.id))).containsEntry("rematchOffered", false);
		for (int i = 0; i < 10; i++) {
			this.ben.rematch(this.id);
		}
		assertThat(this.ben.rematch(this.id)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
	}

	@RepeatedTest(5)
	void twoClicksOnRematchOpenOneLobby() throws Exception {
		this.ben.surrender(this.id);

		List<Map<String, Object>> answers = atTheSameMoment(
				List.of(() -> json(this.asha.rematch(this.id)), () -> json(this.ben.rematch(this.id))));

		assertThat(answers.getFirst().get("id")).isEqualTo(answers.getLast().get("id"));
		assertThat(json(this.asha.battle(answers.getFirst().get("id")))).containsEntry("status", "READY_CHECK");
	}

	// ---- Helpers

	/** Sends code and waits until the battle knows the verdict, which is a moment after it is saved. */
	private Map<String, Object> submit(Player player, String code) {
		MvcTestResult answer = player.submit(this.id, code);
		assertThat(answer).hasStatus(HttpStatus.ACCEPTED);
		int sent = (int) json(answer).get("revision");
		return waitFor(player, (battle) -> isChecked(battle, "you") && (int) battle.get("revision") > sent);
	}

	private void again(Player first, Player second) {
		this.id = countdown(first, second);
		start();
	}

	private static void assertResult(Map<String, Object> battle, String outcome, String endReason, int xp) {
		assertThat(battle).containsEntry("status", "COMPLETED");
		assertThat(read(battle, "result.outcome")).isEqualTo(outcome);
		assertThat(read(battle, "result.endReason")).isEqualTo(endReason);
		assertThat(battleXp(battle)).isEqualTo(xp);
	}

	/** Without achievements and the bonus of the day, which BattleRewardTest checks. */
	private static int battleXp(Map<String, Object> battle) {
		List<Integer> xp = JsonPath.read(battle, "$.result.reward.lines[?(@.source == 'BATTLE')].xp");
		return xp.isEmpty() ? 0 : xp.getFirst();
	}

	private static void assertPoints(Map<String, Object> battle, String player, int total, int correctness, int time,
			int efficiency, int ratingBefore, int ratingAfter) {
		assertThat(read(battle, "result." + player)).isEqualTo(Map.of("total", total, "correctness", correctness, "time",
				time, "efficiency", efficiency, "ratingBefore", ratingBefore, "ratingAfter", ratingAfter));
	}

	private void assertRecord(String username, int rating, int wins, int losses, int draws, int xp) {
		assertThat(this.jdbc.sql("""
				select rating, wins, losses, draws, (select coalesce(sum(amount), 0) from xp_transactions
					where xp_transactions.user_id = user_statistics.user_id and source_type = 'BATTLE')::integer as xp
				from user_statistics where user_id = (select id from users where username = ?)""").param(username).query().singleRow())
			.isEqualTo(Map.of("rating", rating, "wins", wins, "losses", losses, "draws", draws, "xp", xp));
	}

	private int rating(String username) {
		return this.jdbc
			.sql("select rating from user_statistics join users on users.id = user_id where username = ?")
			.param(username)
			.query(Integer.class)
			.single();
	}

}
