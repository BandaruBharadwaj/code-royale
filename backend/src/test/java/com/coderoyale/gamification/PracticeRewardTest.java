package com.coderoyale.gamification;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static com.coderoyale.submission.EchoQuestion.RIGHT;
import static com.coderoyale.submission.EchoQuestion.WRONG;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;
import com.coderoyale.TestSandbox;
import com.coderoyale.evaluation.service.SandboxReadyEvent;
import com.coderoyale.submission.EchoQuestion;

import com.jayway.jsonpath.JsonPath;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** What players get for solving questions in practice. */
@ApplicationTest
class PracticeRewardTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	@Autowired
	private TestSandbox sandbox;

	@Autowired
	private ApplicationEventPublisher events;

	private Browser asha;

	private int programs;

	@BeforeEach
	void prepare() {
		EchoQuestion.create(this.jdbc);
		// The middle of a day, so that no test crosses midnight by accident
		this.clock.stop();
		Instant noon = this.clock.instant().truncatedTo(ChronoUnit.DAYS).plus(Duration.ofHours(36));
		this.clock.advance(Duration.between(this.clock.instant(), noon));
		this.asha = new Browser(this.mvc);
		this.asha.register("Asha");
	}

	@AfterEach
	void cleanUp() {
		this.sandbox.reset();
		try {
			Awaitility.await().until(() -> count("submissions where status in ('QUEUED', 'RUNNING')") == 0);
		}
		finally {
			this.jdbc.sql("delete from submissions").update();
			this.jdbc.sql("delete from users").update();
			EchoQuestion.remove(this.jdbc);
			this.clock.reset();
		}
	}

	// ---- The first solution

	@Test
	void firstSolutionIsWorthXp() {
		Map<String, Object> submission = submit(RIGHT);

		assertThat(submission).containsEntry("status", "ACCEPTED");
		assertThat(lines()).containsExactly("PRACTICE 40", "DAILY 10", "ACHIEVEMENT FIRST_SOLVE 25");
		Map<String, Object> progress = progress();
		assertThat(read(progress, "progress.xp")).isEqualTo(75);
		assertThat(progress).containsEntry("coins", 7);
		assertThat(this.jdbc.sql("select distinct event_id from xp_transactions").query(String.class).single())
			.isEqualTo(submission.get("id"));
	}

	@Test
	void playerIsToldAboutIt() {
		submit(RIGHT);

		Map<String, Object> news = json(this.asha.get("/api/v1/notifications"));

		assertThat(news).containsEntry("unread", 1);
		Map<String, Object> only = JsonPath.read(news, "$.items[0]");
		assertThat(only).containsEntry("type", "REWARD").containsEntry("read", false);
		assertThat(only.get("payload")).as("exactly this, and nothing secret").isEqualTo(JsonPath.read("""
				{"battleId": null, "reward": {"xp": 75, "newLevel": null, "newRank": null, "lines": [
					{"source": "PRACTICE", "name": "Echo", "xp": 40},
					{"source": "DAILY", "name": null, "xp": 10},
					{"source": "ACHIEVEMENT", "name": "First light", "xp": 25}]}}""", "$"));
	}

	@Test
	void questionPaysOnlyOnce() {
		submit(RIGHT);

		assertThat(submit(RIGHT + "// better")).containsEntry("status", "ACCEPTED");

		assertThat(lines()).hasSize(3);
		assertThat(json(this.asha.get("/api/v1/notifications"))).containsEntry("unread", 1);
	}

	@ParameterizedTest
	@CsvSource({ "EASY, 40", "MEDIUM, 60", "HARD, 80" })
	void difficultQuestionsAreWorthMore(String difficulty, int xp) {
		this.jdbc.sql("update coding_questions set difficulty = ? where slug = 'test-echo'").param(difficulty).update();

		submit(RIGHT);

		assertThat(lines()).contains("PRACTICE " + xp);
		assertThat(lines().contains("ACHIEVEMENT FIRST_HARD 100")).isEqualTo(difficulty.equals("HARD"));
	}

	@Test
	void wrongCodeIsWorthNothing() {
		submit(WRONG);
		this.sandbox.setBroken(true);
		assertThat(submit(RIGHT)).containsEntry("status", "SYSTEM_ERROR");

		assertThat(lines()).isEmpty();
		assertThat(json(this.asha.get("/api/v1/notifications"))).containsEntry("unread", 0);
	}

	/** After a restart, the server judges several submissions of one player at the same time. */
	@RepeatedTest(5)
	void solutionsAtTheSameMomentPayOnce() {
		for (int i = 0; i < 6; i++) {
			this.jdbc.sql("""
					insert into submissions (id, user_id, question_id, idempotency_key, code_hash, source_code, status, received_at)
					select ?, users.id, coding_questions.id, ?, ?, ?, 'QUEUED', now() from users, coding_questions
					where username = 'Asha' and slug = 'test-echo'""")
				.params(UUID.randomUUID(), "click " + i, "hash " + i, RIGHT + "// " + i)
				.update();
		}

		this.events.publishEvent(new SandboxReadyEvent());

		Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> count("submissions where status = 'ACCEPTED'") == 6);
		assertThat(lines()).containsExactly("PRACTICE 40", "DAILY 10", "ACHIEVEMENT FIRST_SOLVE 25");
		assertThat(read(progress(), "progress.xp")).isEqualTo(75);
	}

	@Test
	void solvedQuestionsAreMarked() {
		submit(WRONG);
		assertThat(Browser.text(this.asha.get("/api/v1/practice/solved"))).isEqualTo("[]");

		submit(RIGHT);

		assertThat(Browser.text(this.asha.get("/api/v1/practice/solved"))).isEqualTo("[\"test-echo\"]");
		Browser ben = new Browser(this.mvc);
		ben.register("Ben");
		assertThat(Browser.text(ben.get("/api/v1/practice/solved"))).isEqualTo("[]");
	}

	// ---- Days in a row

	@Test
	void everyDayInARowIsWorthMoreUpToTheFifth() {
		for (int day = 1; day <= 7; day++) {
			solveAgain();
			assertThat(read(progress(), "streak.days")).isEqualTo(day);
			nextDay();
		}

		assertThat(lines()).filteredOn((line) -> line.startsWith("DAILY"))
			.containsExactly("DAILY 10", "DAILY 20", "DAILY 30", "DAILY 40", "DAILY 50", "DAILY 50", "DAILY 50");
		assertThat(lines()).contains("ACHIEVEMENT STREAK_3 50", "ACHIEVEMENT STREAK_7 150");
	}

	@Test
	void missedDayEndsTheStreak() {
		solveAgain();
		nextDay();
		solveAgain();
		assertThat(progress().get("streak")).asString().contains("days=2, best=2, countedToday=true");
		nextDay();
		assertThat(progress().get("streak")).asString().contains("days=2, best=2, countedToday=false");
		nextDay();
		assertThat(progress().get("streak")).asString().contains("days=0, best=2, countedToday=false");

		solveAgain();

		assertThat(progress().get("streak")).asString().contains("days=1, best=2, countedToday=true");
		assertThat(lines()).filteredOn((line) -> line.startsWith("DAILY")).last().isEqualTo("DAILY 10");
	}

	@Test
	void dayEndsAtMidnightInUtc() {
		Instant midnight = this.clock.instant().plus(Duration.ofHours(12));
		assertThat(read(progress(), "streak.dayEndsAt")).isEqualTo(midnight.toString());
		solveAgain();
		this.clock.advance(Duration.ofHours(12).minusSeconds(1));
		this.asha.refresh();
		assertThat(read(progress(), "streak.countedToday")).isEqualTo(true);

		this.clock.advance(Duration.ofSeconds(1));

		assertThat(read(progress(), "streak.countedToday")).isEqualTo(false);
		assertThat(read(progress(), "streak.dayEndsAt")).isEqualTo(midnight.plus(Duration.ofDays(1)).toString());
	}

	/** The player cannot help it if the sandbox is slow. */
	@Test
	void dayOnWhichTheCodeArrivedCounts() {
		this.clock.advance(Duration.ofHours(12).minusSeconds(1));
		this.asha.refresh();
		this.sandbox.hold("late");
		MvcTestResult sent = send(RIGHT + "// late");
		this.clock.advance(Duration.ofMinutes(1));

		this.sandbox.open();

		waitForVerdict(sent);
		assertThat(this.jdbc.sql("select source_id from xp_transactions where source_type = 'DAILY'")
			.query(String.class)
			.single()).isEqualTo(this.clock.instant().minus(Duration.ofDays(1)).toString().substring(0, 10));
		assertThat(progress().get("streak")).asString().contains("days=1, best=1, countedToday=false");
	}

	// ---- Achievements

	@ParameterizedTest(name = "after {0} mistakes: {1}")
	@CsvSource({ "4, false", "5, true" })
	void neverGiveUp(int mistakes, boolean unlocked) {
		for (int i = 0; i < mistakes; i++) {
			submit(WRONG + "// " + i);
		}
		this.sandbox.setBroken(true);
		assertThat(submit(RIGHT)).as("not a mistake of the player").containsEntry("status", "SYSTEM_ERROR");
		this.sandbox.setBroken(false);

		submit(RIGHT);

		assertThat(lines().contains("ACHIEVEMENT PERSISTENT 75")).isEqualTo(unlocked);
	}

	/** They count, although they were solved before there were achievements. */
	@Test
	void earlierSolutionsCount() {
		int others = this.jdbc.sql("""
				insert into submissions (id, user_id, question_id, idempotency_key, code_hash, source_code, status,
					tests_passed, tests_total, received_at)
				select gen_random_uuid(), users.id, coding_questions.id, 'old ' || slug, 'hash', 'code', 'ACCEPTED', 1, 1, now()
				from users, coding_questions where username = 'Asha' and slug <> 'test-echo' order by slug limit 9""")
			.update();
		assertThat(others).isEqualTo(9);
		assertThat(achievement("SOLVED_10")).containsEntry("progress", 9).containsEntry("unlockedAt", null);

		submit(RIGHT);

		assertThat(lines()).contains("ACHIEVEMENT FIRST_SOLVE 25", "ACHIEVEMENT SOLVED_5 50",
				"ACHIEVEMENT SOLVED_10 150", "ACHIEVEMENT ALL_ROUNDER 100", "ACHIEVEMENT FIRST_HARD 100");
		assertThat(achievement("SOLVED_10")).containsEntry("progress", 10)
			.containsEntry("unlockedAt", this.clock.instant().toString());
	}

	@Test
	void everybodySeesWhatAPlayerHasUnlocked() {
		solveAgain();
		nextDay();
		solveAgain();
		nextDay();
		solveAgain();
		Browser ben = new Browser(this.mvc);
		ben.register("Ben");

		List<String> codes = JsonPath.read(Browser.text(ben.get("/api/v1/players/asha/achievements")), "$[*].code");

		assertThat(codes).as("the newest first").containsExactly("STREAK_3", "FIRST_SOLVE");
		assertThat(Browser.text(this.asha.get("/api/v1/players/Ben/achievements"))).isEqualTo("[]");
		assertThat(ben.get("/api/v1/players/nobody/achievements")).hasStatus(HttpStatus.NOT_FOUND);
		this.jdbc.sql("update users set status = 'BLOCKED' where username = 'Asha'").update();
		assertThat(ben.get("/api/v1/players/Asha/achievements")).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void ownProgressIsShownForAllAchievements() {
		submit(RIGHT);

		List<Map<String, Object>> all = JsonPath.read(Browser.text(this.asha.get("/api/v1/achievements")), "$");

		assertThat(all).hasSize(16);
		assertThat(all.getFirst()).containsOnlyKeys("code", "title", "description", "goal", "progress", "xp",
				"unlockedAt");
		assertThat(achievement("FIRST_SOLVE")).containsEntry("progress", 1).containsEntry("goal", 1);
		assertThat(achievement("SOLVED_5")).containsEntry("progress", 1).containsEntry("goal", 5);
		assertThat(achievement("RATING_1200")).containsEntry("progress", 1000).containsEntry("unlockedAt", null);
		assertThat(achievement("CLEAN_WIN")).containsEntry("progress", 0);
	}

	// ---- Helpers

	/** Code that nobody has sent before, because the same code is not judged twice. */
	private void solveAgain() {
		this.programs++;
		assertThat(submit(RIGHT + "// day " + this.programs)).containsEntry("status", "ACCEPTED");
	}

	private void nextDay() {
		this.clock.advance(Duration.ofDays(1));
		this.asha.refresh();
	}

	private MvcTestResult send(String code) {
		return this.asha.post("/api/v1/questions/test-echo/submissions", Map.of("sourceCode", code),
				UUID.randomUUID().toString());
	}

	private Map<String, Object> submit(String code) {
		return waitForVerdict(send(code));
	}

	private Map<String, Object> waitForVerdict(MvcTestResult sent) {
		Object id = json(sent).get("id");
		return Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.until(() -> json(this.asha.get("/api/v1/submissions/" + id)),
					(answer) -> !List.of("QUEUED", "RUNNING").contains(answer.get("status")));
	}

	private Map<String, Object> progress() {
		return json(this.asha.get("/api/v1/users/me/progress"));
	}

	private Map<String, Object> achievement(String code) {
		return JsonPath
			.<List<Map<String, Object>>>read(Browser.text(this.asha.get("/api/v1/achievements")),
					"$[?(@.code == '" + code + "')]")
			.getFirst();
	}

	/** For example "ACHIEVEMENT FIRST_SOLVE 25". */
	private List<String> lines() {
		return this.jdbc.sql("""
				select source_type || case when source_type = 'ACHIEVEMENT' then ' ' || source_id else '' end || ' ' || amount
				from xp_transactions order by id""").query(String.class).list();
	}

	private long count(String rows) {
		return this.jdbc.sql("select count(*) from " + rows).query(Long.class).single();
	}

}
