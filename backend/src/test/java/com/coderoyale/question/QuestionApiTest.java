package com.coderoyale.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestSandbox;
import com.coderoyale.evaluation.service.SandboxReadyEvent;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.jayway.jsonpath.JsonPath;

/** What players can read about questions, and how admins write them. */
@ApplicationTest
@TestInstance(Lifecycle.PER_CLASS)
class QuestionApiTest {

	private static final String ADMIN = "/api/v1/admin/questions";

	private static final String PLAYER = "/api/v1/questions";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestSandbox sandbox;

	@Autowired
	private ApplicationEventPublisher events;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping endpoints;

	private Browser admin;

	private Browser player;

	/** Only once, because creating accounts is slow on purpose. */
	@BeforeAll
	void signIn() {
		this.player = new Browser(this.mvc);
		this.player.register("Asha");
		this.admin = new Browser(this.mvc);
		this.admin.register("Boss");
		this.jdbc.sql("""
				insert into user_roles select users.id, roles.id from users, roles
				where users.username = 'Boss' and roles.name = 'ADMIN'""").update();
		this.admin.refresh();
	}

	@AfterEach
	void removeQuestions() {
		this.sandbox.reset();
		this.jdbc.sql("delete from submissions").update();
		this.jdbc.sql("delete from coding_questions where slug like 'test-%'").update();
	}

	@AfterAll
	void removeUsers() {
		this.jdbc.sql("delete from users").update();
	}

	// ---- Players

	@Test
	void listHasTheFirstQuestionsFromEasyToHard() {
		String list = Browser.text(this.player.get(PLAYER));

		assertThat(JsonPath.<List<String>>read(list, "$[*].difficulty")).hasSize(12)
			.isSortedAccordingTo((one, other) -> "EASY MEDIUM HARD".indexOf(one) - "EASY MEDIUM HARD".indexOf(other));
		assertThat(JsonPath.<Map<String, Object>>read(list, "$[0]")).containsExactlyInAnyOrderEntriesOf(Map.of("slug",
				"energy-refills", "title", "Energy refills", "difficulty", "EASY", "topic", "LOOPS_AND_CONDITIONS"));
	}

	@Test
	void playerSeesEverythingNeededToSolveAQuestion() {
		MvcTestResult result = this.player.get(PLAYER + "/power-pair");

		assertThat(result).hasStatusOk();
		Map<String, Object> question = JsonPath.read(Browser.text(result), "$");
		assertThat(question).containsOnlyKeys("slug", "title", "difficulty", "topic", "statement", "starterCode",
				"timeLimitMs", "examples", "hiddenTests");
		assertThat(question).containsEntry("title", "Power pair").containsEntry("hiddenTests", 7);
		assertThat((String) question.get("starterCode")).contains("int[] findPair(int[] powers, int target) {");
		assertThat(question.get("examples")).asInstanceOf(InstanceOfAssertFactories.LIST)
			.hasSize(3)
			.first()
			.isEqualTo(Map.of("arguments",
					List.of(Map.of("name", "powers", "value", "[2,7,11,4]"), Map.of("name", "target", "value", "9")),
					"expected", "[0,1]"));
	}

	/** Asks every address that a player can open, so it also protects pages that are built later. */
	@Test
	void noAnswerForPlayersContainsASecret() {
		publish(create(draftWithSecrets("test-published")));
		create(draftWithSecrets("test-draft"));
		archive(publish(create(draftWithSecrets("test-archived"))));
		int answers = 0;
		for (String slug : List.of("test-published", "test-draft", "test-archived", "power-pair")) {
			for (var mapping : this.endpoints.getHandlerMethods().keySet()) {
				for (String path : mapping.getPatternValues()) {
					for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
						if (path.startsWith("/api/") && !path.startsWith("/api/v1/auth/")) {
							MvcTestResult result = this.player.send(HttpMethod.valueOf(method.name()),
									path.replaceAll("\\{[^}]+}", slug), null);
							answers++;
							assertThat(Browser.text(result)).as(method + " " + path)
								.doesNotContain("SECRET", "referenceSolution", "\"hidden\"");
						}
					}
				}
			}
		}
		assertThat(answers).isGreaterThan(40);
		assertThat(Browser.text(this.player.get(PLAYER))).contains("test-published")
			.doesNotContain("test-draft", "test-archived");
		assertThat(Browser.text(this.admin.get(ADMIN + "/" + idOf("test-published")))).contains("SECRET-INPUT",
				"SECRET-ANSWER", "SECRET-SOLUTION");
	}

	@Test
	void draftsAndArchivedQuestionsLookLikeUnknownOnes() {
		create(draft("test-draft"));
		archive(publish(create(draft("test-archived"))));

		String unknown = Browser.text(this.player.get(PLAYER + "/test-unknown"));
		for (String slug : List.of("test-draft", "test-archived")) {
			MvcTestResult result = this.player.get(PLAYER + "/" + slug);
			assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
			assertThat(Browser.text(result)).isEqualTo(unknown.replace("test-unknown", slug));
		}
	}

	@Test
	void largeNumbersArriveUnchanged() {
		Map<String, Object> draft = draft("test-large");
		draft.put("returnType", "long");
		draft.put("tests", List.of(test(false, "[[1], 2]", "9007199254740993"), test(true, "[[1], 2]", "-9223372036854775808")));
		Long id = publish(create(draft));

		assertThat(this.player.get(PLAYER + "/test-large")).bodyJson()
			.extractingPath("$.examples[0].expected")
			.isEqualTo("9007199254740993");
		assertThat(this.admin.get(ADMIN + "/" + id)).bodyJson()
			.extractingPath("$.content.tests[1].expected")
			.isEqualTo("-9223372036854775808");
	}

	@Test
	void playersCannotUseAnyAdminAddress() {
		Long id = create(draft("test-draft"));

		assertThat(this.player.get(ADMIN)).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.player.get(ADMIN + "/" + id)).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.player.send(HttpMethod.POST, ADMIN, draft("test-mine"))).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.player.send(HttpMethod.PUT, ADMIN + "/" + id, draft("test-mine")))
			.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.player.send(HttpMethod.POST, ADMIN + "/" + id + "/verify", null))
			.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.player.send(HttpMethod.POST, ADMIN + "/" + id + "/publish", null))
			.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(this.player.send(HttpMethod.POST, ADMIN + "/" + id + "/archive", null))
			.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(statusOf("test-draft")).isEqualTo("DRAFT");
	}

	// ---- Admins

	@Test
	void questionGoesFromDraftToPlayersAndBack() {
		MvcTestResult created = this.admin.send(HttpMethod.POST, ADMIN, draft("test-new"));
		assertThat(created).hasStatus(HttpStatus.CREATED).bodyJson().extractingPath("$.status").isEqualTo("DRAFT");
		Long id = idOf("test-new");
		assertThat(this.player.get(PLAYER + "/test-new")).hasStatus(HttpStatus.NOT_FOUND);

		publish(id);
		assertThat(this.player.get(PLAYER + "/test-new")).hasStatusOk();

		archive(id);
		assertThat(this.player.get(PLAYER + "/test-new")).hasStatus(HttpStatus.NOT_FOUND);

		publish(id);
		assertThat(this.player.get(PLAYER + "/test-new")).hasStatusOk();
	}

	@Test
	void onlyCheckedQuestionsCanBePublished() {
		Long id = create(draft("test-new"));
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/publish", null)).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.asString()
			.startsWith("First check our solution");

		String result = Browser.text(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/verify", null));

		assertThat(JsonPath.<String>read(result, "$.verdict")).isEqualTo("ACCEPTED");
		assertThat(JsonPath.<List<String>>read(result, "$.tests[*].answer")).containsExactly("9", "0", "-10");
		assertThat(this.admin.get(ADMIN + "/" + id)).bodyJson().extractingPath("$.referenceTimeMs").isEqualTo(100);
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/publish", null)).hasStatusOk();

		archive(id);
		assertThat(this.admin.send(HttpMethod.PUT, ADMIN + "/" + id, draft("test-new"))).hasStatusOk();
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/publish", null))
			.as("a changed question needs a new check")
			.hasStatus(HttpStatus.CONFLICT);
	}

	@Test
	void wrongAnswersOfOurOwnAreFound() {
		Map<String, Object> draft = draft("test-wrong");
		draft.put("tests", List.of(test(false, "[[1, 2], 3]", "9"), test(true, "[[1], 1]", "2")));
		Long id = create(draft);

		MvcTestResult result = this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/verify", null);

		assertThat(result).hasStatusOk();
		assertThat(JsonPath.<String>read(Browser.text(result), "$.verdict")).isEqualTo("WRONG_ANSWER");
		assertThat(JsonPath.<String>read(Browser.text(result), "$.tests[1].answer")).isEqualTo("1");
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/publish", null))
			.hasStatus(HttpStatus.CONFLICT);
	}

	/** The computer is sometimes busy, so a single time could be far from what is usual. */
	@Test
	void middleOfFiveMeasurementsCounts() {
		Long id = create(draft("test-new"));
		this.sandbox.setTimes("weightedSum", 1_600, 210, 190, 900, 230);

		String result = Browser.text(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/verify", null));

		assertThat(JsonPath.<Integer>read(result, "$.cpuMillis")).isEqualTo(230);
		assertThat(this.admin.get(ADMIN + "/" + id)).bodyJson().extractingPath("$.referenceTimeMs").isEqualTo(230);
	}

	@Test
	void unfinishedMeasurementDoesNotCount() {
		Long id = create(draft("test-new"));
		this.sandbox.failAfter(4);

		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/verify", null))
			.hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(this.admin.get(ADMIN + "/" + id)).bodyJson().extractingPath("$.referenceTimeMs").isNull();
	}

	@Test
	void serverMeasuresQuestionsWithoutATimeAfterTheStart() {
		Long id = create(draft("test-new"));
		this.jdbc.sql("update coding_questions set status = 'PUBLISHED' where id = ?").param(id).update();
		this.sandbox.setTimes("weightedSum", 1_600, 210, 190, 900, 230);

		this.events.publishEvent(new SandboxReadyEvent());

		Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.untilAsserted(() -> assertThat(this.admin.get(ADMIN + "/" + id)).bodyJson()
				.extractingPath("$.referenceTimeMs")
				.isEqualTo(230));
	}

	/** Otherwise players could get a version that nobody has checked. */
	@Test
	void checkDoesNotCountForAVersionThatCameLater() throws Exception {
		Long id = create(draft("test-new"));
		this.sandbox.close();
		var check = CompletableFuture
			.supplyAsync(() -> this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/verify", null));
		Awaitility.await().until(() -> !this.sandbox.getPrograms().isEmpty());
		assertThat(this.admin.send(HttpMethod.PUT, ADMIN + "/" + id, draft("test-new"))).hasStatusOk();
		this.sandbox.open();

		assertThat(check.get()).hasStatusOk();
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/publish", null))
			.hasStatus(HttpStatus.CONFLICT);
	}

	@Test
	void adminReadsBackWhatTheyWrote() {
		Map<String, Object> draft = draft("test-new");
		draft.put("statement", "Zwei Zeilen\n\tüber `code` 🎮 <script>alert(1)</script>");

		String saved = Browser.text(this.admin.get(ADMIN + "/" + create(draft)));

		assertThat(JsonPath.<Map<String, Object>>read(saved, "$.content")).isEqualTo(draft);
	}

	@Test
	void listForAdminsCountsTests() {
		create(draft("test-new"));

		String list = Browser.text(this.admin.get(ADMIN));

		assertThat(JsonPath.<List<Map<String, Object>>>read(list, "$[?(@.slug == 'test-new')]")).singleElement()
			.satisfies((question) -> assertThat(question).containsEntry("status", "DRAFT")
				.containsEntry("publicTests", 1)
				.containsEntry("hiddenTests", 2));
		assertThat(JsonPath.<List<Integer>>read(list, "$[?(@.status == 'PUBLISHED')].hiddenTests")).hasSize(12)
			.containsOnly(7);
	}

	@Test
	void editReplacesEverything() {
		Long id = create(draft("test-old"));
		Map<String, Object> changed = draft("test-changed");
		changed.put("methodName", "total");
		changed.put("returnType", "String");
		changed.put("parameters", List.of(Map.of("name", "word", "type", "String")));
		changed.put("tests", List.of(test(true, "[\"a\"]", "\"b\""), test(false, "[\"c\"]", "\"d\"")));

		MvcTestResult result = this.admin.send(HttpMethod.PUT, ADMIN + "/" + id, changed);

		assertThat(result).hasStatusOk();
		String saved = Browser.text(this.admin.get(ADMIN + "/" + id));
		assertThat(JsonPath.<Map<String, Object>>read(saved, "$.content")).isEqualTo(changed);
		assertThat(JsonPath.<String>read(saved, "$.starterCode")).contains("String total(String word) {")
			.contains("return \"\";");
	}

	@Test
	void publishedQuestionCannotChangeUnderThePlayers() {
		Long id = publish(create(draft("test-live")));

		assertThat(this.admin.send(HttpMethod.PUT, ADMIN + "/" + id, draft("test-changed")))
			.hasStatus(HttpStatus.CONFLICT);
		assertThat(statusOf("test-live")).isEqualTo("PUBLISHED");

		archive(id);
		assertThat(this.admin.send(HttpMethod.PUT, ADMIN + "/" + id, draft("test-changed"))).hasStatusOk();
		assertThat(statusOf("test-changed")).isEqualTo("ARCHIVED");
	}

	@Test
	void judgedQuestionKeepsItsTests() {
		Long id = create(draft("test-judged"));
		this.jdbc.sql("""
				with sent as (
					insert into submissions (id, user_id, question_id, idempotency_key, code_hash, source_code, status, received_at)
					select gen_random_uuid(), users.id, ?, 'click', 'hash', 'code', 'WRONG_ANSWER', now()
					from users where username = 'Asha' returning id)
				insert into submission_results (submission_id, test_case_id, verdict)
				select sent.id, test_cases.id, 'WRONG_ANSWER' from sent, test_cases where question_id = ?""")
			.params(id, id)
			.update();

		MvcTestResult result = this.admin.send(HttpMethod.PUT, ADMIN + "/" + id, draft("test-changed"));

		assertThat(result).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.asString()
			.contains("Create a new one");
		assertThat(this.admin.get(ADMIN + "/" + id)).bodyJson()
			.extractingPath("$.content.tests.length()")
			.isEqualTo(3);
	}

	@Test
	void twoQuestionsCannotShareAnAddress() {
		create(draft("test-one"));
		Long other = create(draft("test-other"));

		for (MvcTestResult result : List.of(this.admin.send(HttpMethod.POST, ADMIN, draft("test-one")),
				this.admin.send(HttpMethod.PUT, ADMIN + "/" + other, draft("test-one")))) {
			assertThat(result).hasStatus(HttpStatus.CONFLICT)
				.bodyJson()
				.extractingPath("$.errors.slug")
				.isEqualTo("Another question has this address");
		}
		assertThat(statusOf("test-other")).isEqualTo("DRAFT");
	}

	@Test
	void unknownQuestionIsNotFound() {
		assertThat(this.admin.get(ADMIN + "/0")).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.admin.send(HttpMethod.PUT, ADMIN + "/0", draft("test-new"))).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/0/verify", null)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/0/publish", null)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/0/archive", null)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.admin.get(ADMIN + "/abc")).hasStatus(HttpStatus.BAD_REQUEST);
	}

	static Stream<Arguments> mistakes() {
		List<Object> tooMany = new ArrayList<>();
		for (int i = 0; i < 51; i++) {
			tooMany.add(test(i > 0, "[[" + i + "], 2]", "3"));
		}
		return Stream.of(arguments("slug", "slug", "Two Numbers"), arguments("slug", "slug", "test-" + "x".repeat(80)),
				arguments("slug", "slug", "test--x"), arguments("title", "title", "   "),
				arguments("title", "title", "two\nlines"), arguments("title", "title", "x".repeat(121)),
				arguments("statement", "statement", ""), arguments("statement", "statement", "NUL \0"),
				arguments("statement", "statement", "x".repeat(10_001)), arguments("difficulty", "difficulty", null),
				arguments("topic", "topic", null), arguments("battleMinutes", "battleMinutes", 4),
				arguments("battleMinutes", "battleMinutes", 61), arguments("timeLimitMs", "timeLimitMs", 499),
				arguments("timeLimitMs", "timeLimitMs", 5001), arguments("referenceSolution", "referenceSolution", " "),
				arguments("methodName", "methodName", "class"), arguments("methodName", "methodName", "Add"),
				arguments("methodName", "methodName", "add()"), arguments("returnType", "returnType", "Object"),
				arguments("returnType", "returnType", "Runtime.getRuntime()"),
				arguments("parameters", "parameters", List.of()),
				arguments("parameters[1].name", "parameters", parameters("numbers", "int[]", "numbers", "int")),
				arguments("parameters[1].name", "parameters", parameters("numbers", "int[]", "a, int b", "int")),
				arguments("parameters[0].type", "parameters", parameters("numbers", "int []", "factor", "int")),
				arguments("tests", "tests", List.of(test(true, "[[1], 2]", "3"), test(true, "[[1], 3]", "3"))),
				arguments("tests", "tests", List.of(test(false, "[[1], 2]", "3"), test(false, "[[1], 3]", "3"))),
				arguments("tests", "tests", List.of(test(false, "[[1], 2]", "3"))), arguments("tests", "tests", tooMany),
				arguments("tests[0].hidden", "tests", tests(null, "[[1], 2]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[1], 2", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "7", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[1]]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[1], 2, 3]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[1.5], 2]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[null], 2]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[1], 2147483648]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[1], 2] [[1], 2]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[" + "[".repeat(2000) + "]".repeat(2000) + ", 2]", "3")),
				arguments("tests[0].arguments", "tests", tests(false, "[[" + "1,".repeat(200) + "1], 2]", "3")),
				arguments("tests[0].expected", "tests", tests(false, "[[1], 2]", "\"3\"")),
				arguments("tests[0].expected", "tests", tests(false, "[[1], 2]", "three")),
				arguments("tests[0].expected", "tests", tests(false, "[[1], 2]", "")));
	}

	@ParameterizedTest(name = "{index}: {0}")
	@MethodSource("mistakes")
	void mistakesAreMarkedAtTheirField(String marked, String field, Object value) {
		Map<String, Object> draft = draft("test-wrong");
		draft.put(field, value);

		MvcTestResult result = this.admin.send(HttpMethod.POST, ADMIN, draft);

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(JsonPath.<Map<String, String>>read(Browser.text(result), "$.errors")).containsOnlyKeys(marked);
		assertThat(this.jdbc.sql("select count(*) from coding_questions where slug like 'test-%'")
			.query(Long.class)
			.single()).isZero();
	}

	@Test
	void unreadableQuestionsAreRefused() {
		for (Object body : List.of("{", "[]", "null", "{\"topic\": \"COOKING\"}", "{\"tests\": 5}")) {
			assertThat(this.admin.send(HttpMethod.POST, ADMIN, body)).as("%s", body).hasStatus(HttpStatus.BAD_REQUEST);
		}
	}

	@Test
	void longestAllowedTextsAreSaved() {
		Map<String, Object> draft = draft("test-" + "x".repeat(75));
		draft.put("title", "ü".repeat(120));
		draft.put("statement", "🎮".repeat(10_000));
		draft.put("referenceSolution", "\n".repeat(49_999) + "x");

		assertThat(this.admin.send(HttpMethod.POST, ADMIN, draft)).hasStatus(HttpStatus.CREATED);
	}

	// ---- Helpers

	private static Map<String, Object> draft(String slug) {
		Map<String, Object> draft = new LinkedHashMap<>();
		draft.put("slug", slug);
		draft.put("title", "Weighted sum");
		draft.put("statement", "Add all numbers and multiply the sum.");
		draft.put("difficulty", "EASY");
		draft.put("topic", "ARRAYS");
		draft.put("methodName", "weightedSum");
		draft.put("returnType", "int");
		draft.put("parameters", parameters("numbers", "int[]", "factor", "int"));
		draft.put("battleMinutes", 15);
		draft.put("timeLimitMs", 2000);
		draft.put("referenceSolution", """
				class Solution {
					int weightedSum(int[] numbers, int factor) {
						return factor * java.util.Arrays.stream(numbers).sum();
					}
				}""");
		draft.put("tests", List.of(test(false, "[[1, 2], 3]", "9"), test(true, "[[], 1]", "0"),
				test(true, "[[-5], 2]", "-10")));
		return draft;
	}

	private static Map<String, Object> draftWithSecrets(String slug) {
		Map<String, Object> draft = draft(slug);
		draft.put("returnType", "String");
		draft.put("parameters", List.of(Map.of("name", "word", "type", "String")));
		draft.put("referenceSolution", "class Solution { /* SECRET-SOLUTION */ }");
		draft.put("tests",
				List.of(test(false, "[\"open\"]", "\"open\""), test(true, "[\"SECRET-INPUT\"]", "\"SECRET-ANSWER\"")));
		return draft;
	}

	private static List<Object> parameters(String name1, String type1, String name2, String type2) {
		return List.of(Map.of("name", name1, "type", type1), Map.of("name", name2, "type", type2));
	}

	private static Map<String, Object> test(Boolean hidden, String arguments, String expected) {
		Map<String, Object> test = new LinkedHashMap<>();
		test.put("hidden", hidden);
		test.put("arguments", arguments);
		test.put("expected", expected);
		return test;
	}

	private static List<Object> tests(Boolean hidden, String arguments, String expected) {
		return List.of(test(hidden, arguments, expected), test(false, "[[1], 2]", "2"), test(true, "[[], 1]", "0"));
	}

	private Long create(Map<String, Object> draft) {
		assertThat(this.admin.send(HttpMethod.POST, ADMIN, draft)).hasStatus(HttpStatus.CREATED);
		return idOf((String) draft.get("slug"));
	}

	/** As if our solution had passed in the sandbox. */
	private Long publish(Long id) {
		this.jdbc.sql("update coding_questions set reference_time_ms = 100 where id = ?").param(id).update();
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/publish", null)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("PUBLISHED");
		return id;
	}

	private void archive(Long id) {
		assertThat(this.admin.send(HttpMethod.POST, ADMIN + "/" + id + "/archive", null)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("ARCHIVED");
	}

	private Long idOf(String slug) {
		return this.jdbc.sql("select id from coding_questions where slug = ?").param(slug).query(Long.class).single();
	}

	private String statusOf(String slug) {
		return this.jdbc.sql("select status from coding_questions where slug = ?")
			.param(slug)
			.query(String.class)
			.single();
	}

}
