package com.coderoyale.submission;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;
import com.coderoyale.TestSandbox;
import com.coderoyale.evaluation.service.SandboxReadyEvent;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/** Running and submitting code as a player. */
@ApplicationTest
@TestInstance(Lifecycle.PER_CLASS)
class PracticeApiTest {

	private static final String QUESTION = "/api/v1/questions/test-echo";

	private static final String RIGHT = "class Solution { String echo(String word) { return word; } }";

	/** Passes the public tests only. */
	private static final String WRONG = "class Solution { String echo(String word) { return word.length() > 3 ? \"\" : word; } }";

	/** Tries to tell the player what the hidden tests are, in every way that a program has. */
	private static final String TELLTALE = """
			class Solution {
				String echo(String word) {
					System.out.println(word);
					if (word.endsWith("1")) throw new IllegalStateException(word);
					return word + word;
				}
			}""";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestSandbox sandbox;

	@Autowired
	private TestClock clock;

	@Autowired
	private ApplicationEventPublisher events;

	private Browser asha;

	private Browser ben;

	@BeforeAll
	void prepare() {
		this.asha = new Browser(this.mvc);
		this.asha.register("Asha");
		this.ben = new Browser(this.mvc);
		this.ben.register("Ben");
		this.jdbc.sql("""
				with question as (
					insert into coding_questions (slug, title, statement, difficulty, topic, method_signature, starter_code,
						reference_solution, battle_seconds, time_limit_ms, reference_time_ms, status)
					values ('test-echo', 'Echo', 'Say it again', 'EASY', 'STRINGS',
						'{"name": "echo", "returnType": "String", "parameters": [{"name": "word", "type": "String"}]}',
						'code', 'SECRET', 600, 1000, 100, 'PUBLISHED') returning id)
				insert into test_cases (question_id, position, is_hidden, input, expected_output)
				select question.id, test.position, test.hidden, test.input::jsonb, test.answer::jsonb from question, (values
					(1, false, '["one"]', '"one"'), (2, false, '["two"]', '"two"'),
					(3, true, '["SECRET1"]', '"SECRET1"'), (4, true, '["SECRET2"]', '"SECRET2"'))
					as test (position, hidden, input, answer)""").update();
		Awaitility.await()
			.atMost(Duration.ofSeconds(60))
			.until(() -> this.jdbc.sql("select count(*) from coding_questions where reference_time_ms is null")
				.query(Long.class)
				.single() == 0);
	}

	@AfterEach
	void reset() {
		this.sandbox.open();
		Awaitility.await()
			.until(() -> this.jdbc.sql("select count(*) from submissions where status in ('QUEUED', 'RUNNING')")
				.query(Long.class)
				.single() == 0);
		this.sandbox.reset();
		this.jdbc.sql("delete from submissions").update();
		// The limit per minute starts again, and the sign-in must not expire
		this.clock.advance(Duration.ofMinutes(2));
		this.asha.refresh();
		this.ben.refresh();
	}

	@AfterAll
	void remove() {
		this.jdbc.sql("delete from coding_questions where slug = 'test-echo'").update();
		this.jdbc.sql("delete from users").update();
		this.clock.reset();
	}

	// ---- Run

	@Test
	void runShowsWhatHappenedInThePublicTests() {
		MvcTestResult result = run(this.asha, """
				class Solution {
					String echo(String word) {
						System.out.println("got " + word);
						return word.equals("one") ? word : word.substring(9);
					}
				}""");

		assertThat(result).hasStatusOk();
		Map<String, Object> answer = JsonPath.read(Browser.text(result), "$");
		assertThat(answer).containsOnlyKeys("verdict", "compilerMessage", "tests")
			.containsEntry("verdict", "RUNTIME_ERROR");
		assertThat(JsonPath.<List<Map<String, Object>>>read(answer, "$.tests")).hasSize(2).satisfies((tests) -> {
			assertThat(tests.get(0)).containsEntry("verdict", "PASSED")
				.containsEntry("answer", "\"one\"")
				.containsEntry("printed", "got one");
			assertThat(tests.get(1)).containsEntry("verdict", "RUNTIME_ERROR")
				.containsEntry("printed", "got two");
			assertThat((String) tests.get(1).get("error")).startsWith("StringIndexOutOfBoundsException: ")
				.endsWith("(line 4)");
		});
		assertThat(numberOfSubmissions()).isZero();
	}

	@Test
	void runNeverGivesHiddenTestsToTheProgram() {
		MvcTestResult result = run(this.asha, TELLTALE);

		assertThat(result).hasStatusOk();
		assertThat(Browser.text(result)).doesNotContain("SECRET");
		assertThat(this.sandbox.getPrograms()).singleElement()
			.satisfies((program) -> assertThat(program.input()).contains("one", "two").doesNotContain("SECRET"));
	}

	@Test
	void compilerMessageArrives() {
		MvcTestResult result = run(this.asha, "class Solution {\n  int x = ;\n}");

		assertThat(result).hasStatusOk().bodyJson().extractingPath("$.verdict").isEqualTo("COMPILE_ERROR");
		assertThat(result).bodyJson()
			.extractingPath("$.compilerMessage")
			.asString()
			.startsWith("Solution.java:2: error: illegal start of expression");
	}

	@Test
	void brokenSandboxIsNotThePlayersFault() {
		this.sandbox.setBroken(true);

		assertThat(run(this.asha, RIGHT)).hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
			.bodyJson()
			.extractingPath("$.detail")
			.asString()
			.contains("Your code is not the problem");
		this.sandbox.setBroken(false);
		assertThat(run(this.asha, RIGHT)).as("the place in the queue is free again").hasStatusOk();
	}

	// ---- Submit

	@Test
	void acceptedSubmissionPassesAllTests() {
		MvcTestResult sent = submit(this.asha, RIGHT);

		assertThat(sent).hasStatus(HttpStatus.ACCEPTED);
		Map<String, Object> verdict = waitForVerdict(this.asha, sent);
		assertThat(verdict).containsOnlyKeys("id", "question", "status", "receivedAt", "compilerMessage", "testsPassed",
				"testsTotal", "runtimeMs", "memoryKb", "tests");
		assertThat(verdict).containsEntry("question", "test-echo")
			.containsEntry("status", "ACCEPTED")
			.containsEntry("testsPassed", 4)
			.containsEntry("testsTotal", 4)
			.containsEntry("runtimeMs", 100)
			.containsEntry("memoryKb", 40_000);
		assertThat(verdict.get("tests")).isEqualTo(List.of(Map.of("hidden", false, "passed", true),
				Map.of("hidden", false, "passed", true), Map.of("hidden", true, "passed", true),
				Map.of("hidden", true, "passed", true)));
		assertThat(this.sandbox.getPrograms()).singleElement()
			.satisfies((program) -> assertThat(program.input()).contains("SECRET1", "SECRET2"));
	}

	@Test
	void hiddenTestsCatchWhatPublicOnesDoNot() {
		assertThat(run(this.asha, WRONG)).bodyJson().extractingPath("$.verdict").isEqualTo("ACCEPTED");

		Map<String, Object> verdict = waitForVerdict(this.asha, submit(this.asha, WRONG));

		assertThat(verdict).containsEntry("status", "WRONG_ANSWER").containsEntry("testsPassed", 2);
	}

	@Test
	void submissionNeverRevealsHiddenTests() {
		MvcTestResult sent = submit(this.asha, TELLTALE);
		waitForVerdict(this.asha, sent);

		assertThat(Browser.text(this.asha.get("/api/v1/submissions/" + idOf(sent)))).contains("WRONG_ANSWER")
			.doesNotContain("SECRET", "SECR", "printed", "answer\"", "error");
		assertThat(this.jdbc.sql("select submissions::text || submission_results::text from submissions "
				+ "join submission_results on submission_id = submissions.id")
			.query(String.class)
			.list()).hasSize(4).noneMatch((row) -> row.contains("SECRET"));
	}

	@Test
	void compileErrorIsSavedWithItsMessage() {
		Map<String, Object> verdict = waitForVerdict(this.asha, submit(this.asha, "class Solution { int x = ; }"));

		assertThat(verdict).containsEntry("status", "COMPILE_ERROR").containsEntry("testsPassed", 0);
		assertThat((String) verdict.get("compilerMessage")).startsWith("Solution.java:1: error:");
	}

	@Test
	void sameClickIsJudgedOnce() {
		String click = UUID.randomUUID().toString();
		this.sandbox.close();
		List<CompletableFuture<String>> answers = IntStream.range(0, 6)
			.mapToObj((i) -> CompletableFuture.supplyAsync(() -> idOf(submit(this.asha, click, RIGHT))))
			.toList();

		assertThat(answers.stream().map(CompletableFuture::join).distinct()).hasSize(1);
		assertThat(numberOfSubmissions()).isOne();
		this.sandbox.open();
	}

	@Test
	void sameCodeIsJudgedOnce() {
		MvcTestResult first = submit(this.asha, WRONG);
		waitForVerdict(this.asha, first);

		assertThat(idOf(submit(this.asha, WRONG))).isEqualTo(idOf(first));
		assertThat(idOf(submit(this.asha, WRONG + " "))).isNotEqualTo(idOf(first));
		assertThat(idOf(submit(this.ben, WRONG))).as("another player").isNotEqualTo(idOf(first));
	}

	@Test
	void everyoneHasOnePlaceInTheQueue() {
		this.sandbox.close();
		MvcTestResult first = submit(this.asha, RIGHT);

		for (MvcTestResult second : List.of(submit(this.asha, WRONG), run(this.asha, WRONG))) {
			assertThat(second).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
				.bodyJson()
				.extractingPath("$.detail")
				.isEqualTo("Your last code is still being checked.");
		}
		assertThat(numberOfSubmissions()).isOne();
		assertThat(submit(this.ben, RIGHT)).as("another player").hasStatus(HttpStatus.ACCEPTED);
		this.sandbox.open();
		assertThat(waitForVerdict(this.asha, first)).containsEntry("status", "ACCEPTED");
	}

	@Test
	void nobodyCanKeepTheSandboxBusy() {
		// The code does not compile, which is the fastest answer
		for (int i = 0; i < 20; i++) {
			assertThat(run(this.asha, "x")).hasStatusOk();
		}
		assertThat(run(this.asha, "x")).hasStatus(HttpStatus.TOO_MANY_REQUESTS).headers().containsHeader("Retry-After");
		assertThat(submit(this.asha, "x")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(numberOfSubmissions()).isZero();
		assertThat(run(this.ben, "x")).hasStatusOk();
		this.clock.advance(Duration.ofMinutes(1));
		assertThat(run(this.asha, "x")).hasStatusOk();
	}

	@Test
	void brokenSandboxDoesNotCountAsAVerdict() {
		this.sandbox.setBroken(true);
		MvcTestResult first = submit(this.asha, RIGHT);
		assertThat(waitForVerdict(this.asha, first)).containsEntry("status", "SYSTEM_ERROR")
			.containsEntry("testsTotal", null)
			.containsEntry("tests", List.of());

		this.sandbox.setBroken(false);
		MvcTestResult second = submit(this.asha, RIGHT);
		assertThat(idOf(second)).as("the same code gets a new chance").isNotEqualTo(idOf(first));
		assertThat(waitForVerdict(this.asha, second)).containsEntry("status", "ACCEPTED");
	}

	@Test
	void unfinishedSubmissionsAreJudgedAfterARestart() {
		this.jdbc.sql("""
				insert into submissions (id, user_id, question_id, idempotency_key, code_hash, source_code, status, received_at)
				select gen_random_uuid(), users.id, coding_questions.id, unfinished.status, unfinished.status, ?,
					unfinished.status, now()
				from users, coding_questions, (values ('QUEUED'), ('RUNNING')) as unfinished (status)
				where username = 'Asha' and slug = 'test-echo'""").param(RIGHT).update();

		this.events.publishEvent(new SandboxReadyEvent());

		Awaitility.await()
			.untilAsserted(() -> assertThat(
					this.jdbc.sql("select status from submissions").query(String.class).list())
				.containsExactly("ACCEPTED", "ACCEPTED"));
	}

	/** The sandbox becomes ready while the first players are already sending code. */
	@ParameterizedTest
	@ValueSource(booleans = { true, false })
	void startingServerDoesNotJudgeAnythingTwice(boolean allWorkersBusy) {
		this.sandbox.close();
		MvcTestResult first = submit(this.asha, RIGHT);
		if (allWorkersBusy) {
			submit(this.ben, RIGHT);
		}
		int programs = allWorkersBusy ? 2 : 1;
		Awaitility.await().until(() -> this.sandbox.getPrograms().size() == programs);

		this.events.publishEvent(new SandboxReadyEvent());
		this.sandbox.open();
		waitForVerdict(this.asha, first);
		// This one waits behind everything that the event has started
		Awaitility.await().until(() -> submit(this.ben, WRONG).getResponse().getStatus() == 202);
		waitForVerdict(this.ben, submit(this.ben, WRONG));

		assertThat(this.sandbox.getPrograms()).hasSize(programs + 1);
		assertThat(waitForVerdict(this.asha, first)).containsEntry("status", "ACCEPTED");
	}

	@Test
	void submissionsOfOthersLookLikeUnknownOnes() {
		String id = idOf(submit(this.asha, RIGHT));

		MvcTestResult result = this.ben.get("/api/v1/submissions/" + id);
		assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
		String unknown = UUID.randomUUID().toString();
		assertThat(Browser.text(this.ben.get("/api/v1/submissions/" + unknown)).replace(unknown, id))
			.isEqualTo(Browser.text(result));
		assertThat(this.asha.get("/api/v1/submissions/" + id)).hasStatusOk();
		assertThat(this.asha.get("/api/v1/submissions/1")).hasStatus(HttpStatus.BAD_REQUEST);
	}

	// ---- Requests that make no sense

	@Test
	void unpublishedQuestionsCannotBeSolved() {
		this.jdbc.sql("update coding_questions set status = 'ARCHIVED' where slug = 'test-echo'").update();
		try {
			assertThat(run(this.asha, RIGHT)).hasStatus(HttpStatus.NOT_FOUND);
			assertThat(submit(this.asha, RIGHT)).hasStatus(HttpStatus.NOT_FOUND);
			assertThat(this.sandbox.getPrograms()).isEmpty();
		}
		finally {
			this.jdbc.sql("update coding_questions set status = 'PUBLISHED' where slug = 'test-echo'").update();
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"sourceCode\": null}", "{\"sourceCode\": \"\"}", "{\"sourceCode\": \" \\n \"}",
			"{\"sourceCode\": \"NUL \\u0000\"}", "{\"sourceCode\": \"half \\ud83c\"}", "{", "[]" })
	void unusableCodeIsRefused(String body) {
		assertThat(this.asha.post(QUESTION + "/run", body)).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.asha.post(QUESTION + "/submissions", body, UUID.randomUUID().toString()))
			.hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(this.sandbox.getPrograms()).isEmpty();
	}

	@Test
	void codeCanHaveFiftyThousandCharacters() {
		String longest = RIGHT + "//🎮" + "é".repeat(50_000 - RIGHT.length() - 3);
		assertThat(longest.codePointCount(0, longest.length())).isEqualTo(50_000);

		assertThat(waitForVerdict(this.asha, submit(this.asha, longest))).containsEntry("status", "ACCEPTED");
		assertThat(submit(this.asha, longest + "x")).hasStatus(HttpStatus.BAD_REQUEST);
	}

	@Test
	void everyClickNeedsANumber() {
		assertThat(this.asha.post(QUESTION + "/submissions", Map.of("sourceCode", RIGHT)))
			.hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(submit(this.asha, "not a uuid", RIGHT)).hasStatus(HttpStatus.BAD_REQUEST);
	}

	// ---- Helpers

	private static MvcTestResult run(Browser browser, String code) {
		return browser.post(QUESTION + "/run", Map.of("sourceCode", code));
	}

	private static MvcTestResult submit(Browser browser, String code) {
		return submit(browser, UUID.randomUUID().toString(), code);
	}

	private static MvcTestResult submit(Browser browser, String click, String code) {
		return browser.post(QUESTION + "/submissions", Map.of("sourceCode", code), click);
	}

	private static String idOf(MvcTestResult submission) {
		return JsonPath.read(Browser.text(submission), "$.id");
	}

	private static Map<String, Object> waitForVerdict(Browser browser, MvcTestResult submission) {
		String path = "/api/v1/submissions/" + idOf(submission);
		return Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.until(() -> JsonPath.<Map<String, Object>>read(Browser.text(browser.get(path)), "$"),
					(answer) -> !List.of("QUEUED", "RUNNING").contains(answer.get("status")));
	}

	private long numberOfSubmissions() {
		return this.jdbc.sql("select count(*) from submissions").query(Long.class).single();
	}

}
