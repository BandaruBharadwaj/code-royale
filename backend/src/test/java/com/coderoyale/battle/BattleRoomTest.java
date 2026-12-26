package com.coderoyale.battle;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static com.coderoyale.submission.EchoQuestion.RIGHT;
import static com.coderoyale.submission.EchoQuestion.TELLTALE;
import static com.coderoyale.submission.EchoQuestion.WRONG;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Predicate;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.Player;
import com.coderoyale.TestClock;
import com.coderoyale.TestSandbox;
import com.coderoyale.battle.service.BattleTimer;
import com.coderoyale.evaluation.service.SandboxReadyEvent;
import com.coderoyale.submission.EchoQuestion;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Asha and Ben play a battle, from the start to the end. */
@ApplicationTest
class BattleRoomTest {

	private static final Duration COUNTDOWN = Duration.ofSeconds(5);

	private static final Duration PAUSE = Duration.ofSeconds(10);

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	@Autowired
	private TestSandbox sandbox;

	@Autowired
	private BattleTimer timer;

	@Autowired
	private ApplicationEventPublisher events;

	private Player asha;

	private Player ben;

	private Object id;

	@BeforeEach
	void startCountdown() {
		EchoQuestion.create(this.jdbc);
		this.asha = new Player(this.mvc, "Asha");
		this.ben = new Player(this.mvc, "Ben");
		this.id = countdown(this.asha, this.ben);
	}

	/** Ten minutes with the question that these tests know. */
	private Object countdown(Player first, Player second) {
		Map<String, Object> lobby = first.challenge("EASY");
		second.join(lobby.get("inviteCode"));
		first.ready(lobby.get("id"));
		second.ready(lobby.get("id"));
		this.jdbc.sql("""
				update battles set deadline_at = starts_at + interval '10 minutes',
					question_id = (select id from coding_questions where slug = 'test-echo')
				where id = ?::uuid""").param(lobby.get("id")).update();
		return lobby.get("id");
	}

	@AfterEach
	void cleanUp() {
		this.sandbox.reset();
		try {
			Awaitility.await()
				.atMost(Duration.ofSeconds(10))
				.until(() -> count("select count(*) from submissions where status in ('QUEUED', 'RUNNING')") == 0);
		}
		finally {
			// Always, so that one failure does not make all other tests fail too
			this.jdbc.sql("delete from submissions").update();
			this.jdbc.sql("delete from battles").update();
			this.jdbc.sql("delete from users").update();
			EchoQuestion.remove(this.jdbc);
			this.clock.reset();
		}
	}

	// ---- The start

	@Test
	void questionAppearsExactlyAtTheStart() {
		this.clock.advance(COUNTDOWN.minusSeconds(2));
		this.timer.check();
		assertThat(json(this.asha.battle(this.id))).containsEntry("status", "COUNTDOWN")
			.containsEntry("question", null);

		// Whoever asks first after the start gets it, even if the timer has not looked yet
		this.clock.advance(Duration.ofSeconds(2));
		Map<String, Object> battle = json(this.asha.battle(this.id));
		assertThat(battle).containsEntry("status", "IN_PROGRESS").containsEntry("endedAt", null);
		assertThat(Duration.between(time(battle, "startsAt"), time(battle, "deadlineAt")))
			.isEqualTo(Duration.ofMinutes(10));
		assertThat(read(battle, "question.slug")).isEqualTo("test-echo");
		assertThat(read(battle, "question.hiddenTests")).isEqualTo(2);
		assertThat(read(battle, "work.submissionsLeft")).isEqualTo(20);
		assertThat(Browser.text(this.asha.battle(this.id))).doesNotContain("SECRET");
	}

	@Test
	void timerStartsTheBattleIfNobodyAsks() {
		this.clock.advance(COUNTDOWN);
		this.timer.check();

		assertThat(status()).isEqualTo("IN_PROGRESS");
	}

	@Test
	void nothingWorksBeforeTheStart() {
		for (MvcTestResult answer : List.of(this.asha.run(this.id, RIGHT), this.asha.submit(this.id, RIGHT),
				this.asha.surrender(this.id))) {
			assertThat(answer).hasStatus(HttpStatus.CONFLICT)
				.bodyJson()
				.extractingPath("$.detail")
				.isEqualTo("This battle has not started yet.");
		}
		assertThat(this.sandbox.getPrograms()).isEmpty();
		assertThat(json(this.asha.battle(this.id))).containsEntry("status", "COUNTDOWN");
	}

	@Test
	void battleThatNobodyCouldPlayDoesNotCount() {
		// The server was off
		this.clock.advance(COUNTDOWN.plusMinutes(10));
		this.timer.check();

		assertThat(status()).isEqualTo("CANCELLED");
		assertPlayersAreFree();
	}

	// ---- Code

	@Test
	void bothSeeHowManyTestsWerePassed() {
		start();

		Map<String, Object> sent = json(this.asha.submit(this.id, WRONG));
		assertThat(read(sent, "work.submissionsLeft")).isEqualTo(19);
		assertThat(read(sent, "work.lastSubmission.status")).isIn("QUEUED", "RUNNING", "WRONG_ANSWER");
		Map<String, Object> mine = waitFor(this.asha, (battle) -> isChecked(battle, "you"));

		assertThat(read(mine, "work.lastSubmission.status")).isEqualTo("WRONG_ANSWER");
		assertThat(read(mine, "work.lastSubmission.testsPassed")).isEqualTo(2);
		assertThat(attempts(mine, "you")).singleElement()
			.satisfies((attempt) -> assertThat(attempt).containsEntry("checked", true).containsEntry("testsPassed", 2));
		assertThat(attempts(mine, "opponent")).isEmpty();

		Map<String, Object> bens = json(this.ben.battle(this.id));
		assertThat(attempts(bens, "opponent")).singleElement()
			.satisfies((attempt) -> assertThat(attempt).containsOnlyKeys("receivedAt", "checked", "testsPassed")
				.containsEntry("testsPassed", 2));
		assertThat(attempts(bens, "you")).isEmpty();
		assertThat(read(bens, "work.lastSubmission")).isNull();
		assertThat(read(bens, "work.submissionsLeft")).isEqualTo(20);
	}

	@Test
	void opponentSeesThatCodeIsBeingChecked() {
		start();
		this.sandbox.close();
		this.asha.submit(this.id, WRONG);

		assertThat(attempts(json(this.ben.battle(this.id)), "opponent")).singleElement()
			.satisfies(
					(attempt) -> assertThat(attempt).containsEntry("checked", false).containsEntry("testsPassed", null));
	}

	@Test
	void nobodyLearnsAnythingAboutHiddenTestsOrForeignCode() {
		start();
		this.asha.submit(this.id, TELLTALE);
		waitFor(this.asha, (battle) -> isChecked(battle, "you"));

		String mine = Browser.text(this.asha.battle(this.id)) + Browser.text(this.asha.current());
		assertThat(mine).contains("WRONG_ANSWER").doesNotContain("SECRET", "printed", "class Solution");
		String bens = Browser.text(this.ben.battle(this.id)) + Browser.text(this.ben.current());
		assertThat(bens).doesNotContain("SECRET", "WRONG_ANSWER", "class Solution", "runtimeMs");
	}

	@Test
	void opponentDoesNotSeeCompilerMessages() {
		start();
		this.asha.submit(this.id, "class Solution { int x = ; }");
		Map<String, Object> mine = waitFor(this.asha, (battle) -> isChecked(battle, "you"));

		assertThat((String) read(mine, "work.lastSubmission.compilerMessage")).contains("illegal start of expression");
		assertThat(Browser.text(this.ben.battle(this.id))).doesNotContain("illegal start", "COMPILE_ERROR");
		assertThat(attempts(json(this.ben.battle(this.id)), "opponent").getFirst()).containsEntry("testsPassed", 0);
	}

	@Test
	void runIsPrivateAndCountsNothing() {
		start();

		assertThat(this.asha.run(this.id, WRONG)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.verdict")
			.isEqualTo("ACCEPTED");

		assertThat(this.sandbox.getPrograms()).singleElement()
			.satisfies((program) -> assertThat(program.input()).doesNotContain("SECRET"));
		assertThat(count("select count(*) from submissions")).isZero();
		assertThat(attempts(json(this.ben.battle(this.id)), "opponent")).isEmpty();
		assertThat(read(json(this.asha.battle(this.id)), "work.submissionsLeft")).isEqualTo(20);
	}

	@Test
	void runningCodeDoesNotStopThePlayerFromSending() {
		start();
		this.sandbox.close();
		try (ExecutorService other = Executors.newSingleThreadExecutor()) {
			Future<MvcTestResult> run = other.submit(() -> this.asha.run(this.id, WRONG));
			Awaitility.await().until(() -> this.sandbox.getPrograms().size() == 1);

			assertThat(this.asha.submit(this.id, RIGHT)).hasStatus(HttpStatus.ACCEPTED);
			this.sandbox.open();
			assertThat(run).succeedsWithin(Duration.ofSeconds(20))
				.satisfies((answer) -> assertThat(answer).hasStatusOk());
		}
	}

	@Test
	void runsAreLimited() {
		start();
		for (int i = 0; i < 20; i++) {
			assertThat(this.asha.run(this.id, "x")).hasStatusOk();
		}

		assertThat(this.asha.run(this.id, "x")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(this.ben.run(this.id, "x")).hasStatusOk();
		assertThat(this.asha.submit(this.id, "x")).as("sending is something else").hasStatus(HttpStatus.ACCEPTED);
	}

	@Test
	void tenSecondsBetweenSubmissions() {
		start();
		this.asha.submit(this.id, "x");
		Map<String, Object> battle = waitFor(this.asha, (now) -> isChecked(now, "you"));
		assertThat(Duration.between(Instant.parse((String) attempts(battle, "you").getFirst().get("receivedAt")),
				Instant.parse((String) read(battle, "work.nextSubmissionAt"))))
			.isEqualTo(PAUSE);

		this.clock.advance(Duration.ofSeconds(5));
		MvcTestResult tooEarly = this.asha.submit(this.id, WRONG);
		assertThat(tooEarly).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(Browser.text(tooEarly)).containsPattern("Wait [1-5] seconds? before you send code again");
		assertThat(this.ben.submit(this.id, WRONG)).as("the opponent has an own limit").hasStatus(HttpStatus.ACCEPTED);
		this.clock.advance(Duration.ofSeconds(5));
		assertThat(this.asha.submit(this.id, WRONG)).hasStatus(HttpStatus.ACCEPTED);
	}

	@Test
	void twentySubmissionsPerBattle() {
		start();
		for (int i = 1; i <= 20; i++) {
			int number = i;
			assertThat(this.asha.submit(this.id, "x" + i)).hasStatus(HttpStatus.ACCEPTED);
			waitFor(this.asha,
					(battle) -> attempts(battle, "you").size() == number && isChecked(battle, "you"));
			this.clock.advance(PAUSE);
		}

		assertThat(read(json(this.asha.battle(this.id)), "work.submissionsLeft")).isEqualTo(0);
		assertThat(this.asha.submit(this.id, RIGHT)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("You have used all 20 submissions of this battle.");
		assertThat(this.ben.submit(this.id, WRONG)).hasStatus(HttpStatus.ACCEPTED);
	}

	@Test
	void onlyOneSubmissionIsCheckedAtATime() {
		start();
		this.sandbox.close();
		this.asha.submit(this.id, WRONG);
		this.clock.advance(PAUSE);

		assertThat(this.asha.submit(this.id, RIGHT)).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("Your last code is still being checked.");
		assertThat(this.ben.submit(this.id, RIGHT)).hasStatus(HttpStatus.ACCEPTED);
	}

	@Test
	void sameCodeIsNotCheckedAgain() {
		start();
		this.asha.submit(this.id, WRONG);
		waitFor(this.asha, (battle) -> isChecked(battle, "you"));
		this.clock.advance(PAUSE);

		assertThat(this.asha.submit(this.id, WRONG)).hasStatus(HttpStatus.CONFLICT);
		assertThat(read(json(this.asha.battle(this.id)), "work.submissionsLeft")).isEqualTo(19);
		assertThat(this.ben.submit(this.id, WRONG)).as("the opponent had the same idea").hasStatus(HttpStatus.ACCEPTED);
	}

	/** The answer was lost, so the browser sends the request again, maybe after the end. */
	@Test
	void repeatedRequestIsRecognised() {
		start();
		UUID click = UUID.randomUUID();
		this.asha.submit(this.id, WRONG, click);

		assertThat(attempts(json(this.asha.submit(this.id, WRONG, click)), "you")).hasSize(1);
		waitFor(this.asha, (battle) -> isChecked(battle, "you"));
		this.clock.advance(Duration.ofMinutes(10));
		assertThat(json(this.asha.submit(this.id, WRONG, click))).containsEntry("status", "COMPLETED");
		assertThat(count("select count(*) from submissions")).isOne();
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"sourceCode\": null}", "{\"sourceCode\": \" \\n \"}",
			"{\"sourceCode\": \"NUL \\u0000\"}", "[]" })
	void unusableCodeIsRefused(String body) {
		start();

		String address = "/api/v1/battles/" + this.id;
		assertThat(this.asha.post(address + "/run", body)).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.asha.post(address + "/submissions", body, UUID.randomUUID().toString()))
			.hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.asha.post(address + "/submissions", Map.of("sourceCode", RIGHT)))
			.as("a click without a number")
			.hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.sandbox.getPrograms()).isEmpty();
	}

	// ---- The end

	/** The time runs out in the middle of a request, a little later in every round. */
	@ParameterizedTest
	@CsvSource({ "1, code", "2, code", "3, code", "4, code", "5, code", "1, surrender", "2, surrender", "3, surrender",
			"4, surrender", "5, surrender" })
	void timeRunsOutDuringARequest(int looksBefore, String action) {
		start();
		this.clock.advance(Duration.ofMinutes(10).minus(Duration.ofSeconds(10L * looksBefore + 5)));
		this.clock.advanceWithEveryLook(Duration.ofSeconds(10));
		MvcTestResult answer = action.equals("code") ? this.asha.submit(this.id, WRONG)
				: this.asha.surrender(this.id);
		this.clock.advanceWithEveryLook(Duration.ZERO);

		assertThat(answer.getResponse().getStatus()).isIn(200, 202, 409);
		assertThat(count("select count(*) from submissions, battles where received_at >= deadline_at")).isZero();
	}

	@Test
	void codeSentInTheLastSecondStillCounts() {
		start();
		this.sandbox.close();
		this.clock.advance(Duration.ofMinutes(10).minusSeconds(2));
		assertThat(this.asha.submit(this.id, WRONG)).hasStatus(HttpStatus.ACCEPTED);

		this.clock.advance(Duration.ofSeconds(2));
		assertThat(this.ben.submit(this.id, RIGHT)).as("one moment too late").hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("This battle is over.");
		this.timer.check();
		Map<String, Object> evaluating = json(this.ben.battle(this.id));
		assertThat(evaluating).containsEntry("status", "EVALUATING")
			.containsEntry("endedAt", evaluating.get("deadlineAt"));
		assertThat(this.asha.tryToChallenge("EASY")).as("not over yet").hasStatus(HttpStatus.CONFLICT);

		this.sandbox.open();
		Map<String, Object> over = waitFor(this.ben, (battle) -> battle.get("status").equals("COMPLETED"));
		assertThat(attempts(over, "opponent").getFirst()).containsEntry("testsPassed", 2);
		assertPlayersAreFree();
	}

	@Test
	void battleWithoutAnyCodeEndsAtTheDeadline() {
		start();
		this.clock.advance(Duration.ofMinutes(10));
		this.timer.check();

		assertThat(status()).isEqualTo("COMPLETED");
		assertPlayersAreFree();
		for (MvcTestResult answer : List.of(this.asha.run(this.id, RIGHT), this.asha.submit(this.id, RIGHT),
				this.asha.surrender(this.id))) {
			assertThat(answer).hasStatus(HttpStatus.CONFLICT)
				.bodyJson()
				.extractingPath("$.detail")
				.isEqualTo("This battle is over.");
		}
		assertThat(read(json(this.asha.battle(this.id)), "question.slug")).isEqualTo("test-echo");
	}

	@Test
	void battleEndsWhenBothHaveSolvedIt() {
		start();
		this.asha.submit(this.id, RIGHT);
		waitFor(this.asha, (battle) -> isChecked(battle, "you"));
		assertThat(status()).as("Ben can still solve it").isEqualTo("IN_PROGRESS");

		this.ben.submit(this.id, RIGHT);

		Map<String, Object> over = waitFor(this.ben, (battle) -> battle.get("status").equals("COMPLETED"));
		assertThat(time(over, "endedAt")).isBefore(time(over, "deadlineAt"));
		assertPlayersAreFree();
	}

	@Test
	void twoSolutionsOfOnePlayerAreNotEnough() {
		start();
		this.asha.submit(this.id, RIGHT);
		waitFor(this.asha, (battle) -> isChecked(battle, "you"));
		this.clock.advance(PAUSE);
		this.asha.submit(this.id, RIGHT + " ");
		waitFor(this.asha, (battle) -> attempts(battle, "you").size() == 2 && isChecked(battle, "you"));

		assertThat(status()).isEqualTo("IN_PROGRESS");
	}

	@Test
	void surrenderEndsTheBattleForBoth() {
		start();

		Map<String, Object> over = json(this.asha.surrender(this.id));

		assertThat(over).containsEntry("status", "COMPLETED");
		assertThat(read(over, "you.state")).isEqualTo("SURRENDERED");
		assertThat(read(json(this.ben.battle(this.id)), "opponent.state")).isEqualTo("SURRENDERED");
		assertThat(json(this.asha.surrender(this.id))).as("a second click").containsEntry("status", "COMPLETED");
		assertThat(this.ben.surrender(this.id)).hasStatus(HttpStatus.CONFLICT);
		assertPlayersAreFree();
	}

	// ---- The sandbox fails

	@Test
	void codeIsCheckedAsSoonAsTheSandboxWorksAgain() {
		start();
		this.sandbox.setBroken(true);
		this.asha.submit(this.id, WRONG);
		waitForFailures(3);
		assertThat(isChecked(json(this.asha.battle(this.id)), "you")).isFalse();
		this.clock.advance(PAUSE);
		assertThat(this.asha.submit(this.id, RIGHT)).as("better code does not have to wait for the sandbox")
			.hasStatus(HttpStatus.ACCEPTED);

		this.sandbox.setBroken(false);

		Map<String, Object> battle = waitFor(this.asha,
				(now) -> attempts(now, "you").stream().allMatch((attempt) -> attempt.get("checked").equals(true)));
		assertThat(attempts(battle, "you")).extracting((attempt) -> attempt.get("testsPassed")).containsExactly(2, 4);
	}

	@Test
	void withoutASandboxNobodyWins() {
		start();
		this.sandbox.setBroken(true);
		this.asha.submit(this.id, RIGHT);
		waitForFailures(2);
		this.clock.advance(Duration.ofMinutes(12));
		this.timer.check();
		assertThat(status()).as("there is still hope").isEqualTo("EVALUATING");

		this.clock.advance(Duration.ofMinutes(1));
		this.timer.check();

		Map<String, Object> over = json(this.ben.battle(this.id));
		assertThat(over).containsEntry("status", "VOID");
		assertThat(attempts(over, "opponent").getFirst()).containsEntry("checked", true)
			.containsEntry("testsPassed", null);
		assertPlayersAreFree();
		this.sandbox.setBroken(false);
		Awaitility.await().during(Duration.ofSeconds(1)).until(() -> status().equals("VOID"));
	}

	@Test
	void surrenderCountsEvenWithoutASandbox() {
		start();
		this.sandbox.setBroken(true);
		this.asha.submit(this.id, RIGHT);
		waitForFailures(2);

		assertThat(json(this.ben.surrender(this.id))).containsEntry("status", "EVALUATING");
		this.clock.advance(Duration.ofMinutes(3));
		this.timer.check();

		assertThat(status()).isEqualTo("COMPLETED");
	}

	/** Otherwise a player who is behind could make the battle void. */
	@Test
	void codeThatBreaksOnlyItsOwnSandboxIsNotTriedForEver() {
		start();
		this.sandbox.setDeadly("BOOM");
		this.asha.submit(this.id, RIGHT + "// BOOM");

		Map<String, Object> battle = waitFor(this.asha, (now) -> isChecked(now, "you"));
		assertThat(read(battle, "work.lastSubmission.status")).isEqualTo("SYSTEM_ERROR");
		assertThat(this.sandbox.getPrograms().stream().filter((program) -> program.source().contains("BOOM"))).hasSize(2);
		assertThat(read(battle, "work.submissionsLeft")).as("it is not counted").isEqualTo(20);

		this.clock.advance(PAUSE);
		assertThat(this.asha.submit(this.id, WRONG)).hasStatus(HttpStatus.ACCEPTED);
		waitFor(this.asha, (now) -> isChecked(now, "you"));
		this.clock.advance(Duration.ofMinutes(10));
		this.timer.check();
		assertThat(status()).isEqualTo("COMPLETED");
	}

	@Test
	void battleContinuesAfterTheServerWasOff() {
		start();
		this.jdbc.sql("""
				insert into submissions (id, user_id, question_id, participant_id, idempotency_key, code_hash, source_code,
					status, received_at)
				select gen_random_uuid(), player.user_id, battle.question_id, player.id, 'click ' || player.id, 'hash', ?,
					'RUNNING', battle.starts_at
				from battle_participants player join battles battle on battle.id = player.battle_id""")
			.param(WRONG)
			.update();
		this.clock.advance(Duration.ofMinutes(11));

		this.timer.check();
		assertThat(status()).isEqualTo("EVALUATING");
		this.events.publishEvent(new SandboxReadyEvent());

		Map<String, Object> over = waitFor(this.asha, (battle) -> battle.get("status").equals("COMPLETED"));
		assertThat(attempts(over, "you").getFirst()).containsEntry("testsPassed", 2);
		assertThat(attempts(over, "opponent").getFirst()).containsEntry("testsPassed", 2);
	}

	// ---- Other players and other pages

	@Test
	void strangersSeeAndChangeNothing() {
		start();
		Player chen = new Player(this.mvc, "Chen");

		for (MvcTestResult answer : List.of(chen.battle(this.id), chen.run(this.id, RIGHT),
				chen.submit(this.id, RIGHT), chen.surrender(this.id))) {
			assertThat(answer).hasStatus(HttpStatus.NOT_FOUND)
				.bodyJson()
				.extractingPath("$.detail")
				.isEqualTo("There is no battle at this address.");
		}
		assertThat(status()).isEqualTo("IN_PROGRESS");
		assertThat(this.sandbox.getPrograms()).isEmpty();
	}

	@Test
	void practiceIsNoWayAroundTheLimits() {
		String practice = "/api/v1/questions/test-echo/";
		Map<String, String> code = Map.of("sourceCode", WRONG);
		assertThat(this.asha.post(practice + "run", code)).as("a refusal would reveal the question").hasStatusOk();
		start();

		for (MvcTestResult answer : List.of(this.asha.post(practice + "run", code),
				this.asha.post(practice + "submissions", code, UUID.randomUUID().toString()))) {
			assertThat(answer).hasStatus(HttpStatus.CONFLICT)
				.bodyJson()
				.extractingPath("$.detail")
				.asString()
				.startsWith("This is the question of your battle.");
		}
		assertThat(new Player(this.mvc, "Chen").post(practice + "run", code)).hasStatusOk();
		this.ben.surrender(this.id);
		assertThat(this.asha.post(practice + "run", code)).hasStatusOk();
	}

	@Test
	void archivedQuestionStaysInTheBattle() {
		start();
		this.jdbc.sql("update coding_questions set status = 'ARCHIVED' where slug = 'test-echo'").update();

		assertThat(read(json(this.asha.battle(this.id)), "question.title")).isEqualTo("Echo");
		assertThat(this.asha.run(this.id, RIGHT)).hasStatusOk();
		this.asha.submit(this.id, RIGHT);
		assertThat(attempts(waitFor(this.asha, (battle) -> isChecked(battle, "you")), "you").getFirst())
			.containsEntry("testsPassed", 4);
	}

	@Test
	void everyChangeHasAHigherNumber() {
		List<Integer> revisions = new ArrayList<>();
		revisions.add(revision());
		start();
		revisions.add(revision());
		this.sandbox.close();
		this.asha.submit(this.id, WRONG);
		revisions.add(revision());
		this.sandbox.open();
		waitFor(this.asha, (battle) -> isChecked(battle, "you"));
		revisions.add(revision());
		this.ben.surrender(this.id);
		revisions.add(revision());

		assertThat(revisions).isSorted().doesNotHaveDuplicates();
		assertThat(revision()).as("looking changes nothing").isEqualTo(revisions.getLast());
	}

	// ---- At the same moment

	@RepeatedTest(5)
	void manyClicksSendTheCodeOnce() throws Exception {
		start();
		List<Callable<MvcTestResult>> clicks = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			String code = WRONG + "//" + i;
			clicks.add(() -> this.asha.submit(this.id, code));
		}

		List<MvcTestResult> answers = atTheSameMoment(clicks);

		assertThat(answers).filteredOn((answer) -> answer.getResponse().getStatus() == 202).hasSize(1);
		assertThat(answers).filteredOn((answer) -> answer.getResponse().getStatus() == 429).hasSize(7);
		assertThat(count("select count(*) from submissions")).isOne();
	}

	@RepeatedTest(5)
	void onlyOneCanSurrender() throws Exception {
		start();

		List<MvcTestResult> answers = atTheSameMoment(
				List.of(() -> this.asha.surrender(this.id), () -> this.ben.surrender(this.id)));

		assertThat(answers).extracting((answer) -> answer.getResponse().getStatus())
			.containsExactlyInAnyOrder(200, 409);
		assertThat(count("select count(*) from battle_participants where state = 'SURRENDERED'")).isOne();
	}

	@RepeatedTest(5)
	void codeAndEndAtTheSameMoment() throws Exception {
		start();
		this.clock.advance(Duration.ofMinutes(10).minusMillis(30));

		List<MvcTestResult> answers = atTheSameMoment(List.of(() -> this.asha.submit(this.id, WRONG), () -> {
			Thread.sleep(30);
			this.timer.check();
			return null;
		}, () -> this.ben.submit(this.id, WRONG)));

		Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> {
			this.timer.check();
			return status().equals("COMPLETED");
		});
		long accepted = answers.stream()
			.filter((answer) -> answer != null && answer.getResponse().getStatus() == 202)
			.count();
		assertThat(count("select count(*) from submissions where status = 'WRONG_ANSWER'")).isEqualTo(accepted);
		assertThat(count("""
				select count(*) from submissions, battles where received_at >= deadline_at""")).isZero();
	}

	// ---- Helpers

	private void start() {
		this.clock.advance(COUNTDOWN);
		this.timer.check();
		assertThat(status()).isEqualTo("IN_PROGRESS");
		this.sandbox.getPrograms().clear();
	}

	private String status() {
		return this.jdbc.sql("select status from battles where id = ?::uuid")
			.param(this.id)
			.query(String.class)
			.single();
	}

	private int revision() {
		return (int) json(this.asha.battle(this.id)).get("revision");
	}

	private long count(String sql) {
		return this.jdbc.sql(sql).query(Long.class).single();
	}

	private Map<String, Object> waitFor(Player player, Predicate<Map<String, Object>> condition) {
		return Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.until(() -> json(player.battle(this.id)), condition);
	}

	/** Every failed try also runs our own solution, to see whether the sandbox works at all. */
	private void waitForFailures(int number) {
		Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> this.sandbox.getPrograms().size() >= 2 * number);
	}

	private void assertPlayersAreFree() {
		assertThat(this.asha.current()).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(this.asha.tryToChallenge("EASY")).hasStatus(HttpStatus.CREATED);
		assertThat(this.ben.tryToChallenge("EASY")).hasStatus(HttpStatus.CREATED);
	}

	/** Whether the last code of this player has a verdict. */
	private static boolean isChecked(Map<String, Object> battle, String player) {
		List<Map<String, Object>> attempts = attempts(battle, player);
		return !attempts.isEmpty() && attempts.getLast().get("checked").equals(true);
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> attempts(Map<String, Object> battle, String player) {
		return (List<Map<String, Object>>) read(battle, player + ".attempts");
	}

	private static Instant time(Map<String, Object> battle, String name) {
		return Instant.parse((String) battle.get(name));
	}

	private static <T> List<T> atTheSameMoment(List<Callable<T>> actions) throws Exception {
		CyclicBarrier sameMoment = new CyclicBarrier(actions.size());
		List<T> answers = new ArrayList<>();
		try (ExecutorService threads = Executors.newFixedThreadPool(actions.size())) {
			List<Future<T>> running = actions.stream().map((action) -> threads.submit(() -> {
				sameMoment.await();
				return action.call();
			})).toList();
			for (Future<T> answer : running) {
				answers.add(answer.get());
			}
		}
		return answers;
	}

}
