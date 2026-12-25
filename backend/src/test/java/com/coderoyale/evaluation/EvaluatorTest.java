package com.coderoyale.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.evaluation.domain.Verdict;
import com.coderoyale.evaluation.service.CodeExecutor;
import com.coderoyale.evaluation.service.CodeExecutor.Execution;
import com.coderoyale.evaluation.service.CodeExecutor.Outcome;
import com.coderoyale.evaluation.service.CodeExecutor.Program;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.JudgedQuestion.JudgedTest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.databind.json.JsonMapper;

/** What the backend makes of the sandbox's output, however strange that is. */
class EvaluatorTest {

	private Program received;

	@Test
	void sandboxGetsInputsButNoAnswers() {
		judge(Outcome.ENDED, "");

		assertThat(this.received.input()).isEqualTo("""
				["f","int",["int","List<String>"],2000]
				[1,["a\\nb"]]
				[2,[]]
				[3,[]]
				""");
		assertThat(this.received.input()).doesNotContain("701", "702", "703");
		assertThat(this.received.cpuLimit()).isEqualTo(Duration.ofSeconds(8));
	}

	@Test
	void everyTestNeedsTheRightAnswer() {
		assertThat(judge(Outcome.ENDED, done("701"), done("702"), done("703")).verdict()).isEqualTo(Verdict.ACCEPTED);

		Evaluation oneWrong = judge(Outcome.ENDED, done("701"), done("0"), done("703"));
		assertThat(oneWrong.verdict()).isEqualTo(Verdict.WRONG_ANSWER);
		assertThat(verdicts(oneWrong)).containsExactly(TestVerdict.PASSED, TestVerdict.WRONG_ANSWER,
				TestVerdict.PASSED);
		assertThat(oneWrong.passedTests()).isEqualTo(2);
		assertThat(oneWrong.tests().get(1).answer()).isEqualTo("0");
	}

	@ParameterizedTest
	@ValueSource(strings = { "\"701\"", "701.0", "[701]", "null", "true", "{}", "701, \"answer\": 0" })
	void similarAnswersAreWrong(String answer) {
		assertThat(judge(Outcome.ENDED, done(answer), done("702"), done("703")).verdict())
			.isEqualTo(Verdict.WRONG_ANSWER);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "hello", "[]", "null", "{", "{\"verdict\":\"PASSED\"}", "{\"verdict\":\"ACCEPTED\"}",
			"{\"verdict\":null}", "{\"passed\":true}", "{\"verdict\":\"DONE\"}", "{\"verdict\":\"DONE\",\"answer\":1e99999999999}" })
	void brokenLinesNeverPass(String line) {
		Evaluation evaluation = judge(Outcome.ENDED, line, line, line);

		assertThat(evaluation.passedTests()).isZero();
		assertThat(evaluation.verdict()).isNotEqualTo(Verdict.ACCEPTED);
	}

	@Test
	void deeplyNestedAnswerDoesNoHarm() {
		assertThat(judge(Outcome.ENDED, done("[".repeat(100_000) + "]".repeat(100_000))).passedTests()).isZero();
	}

	@Test
	void missingTestsFail() {
		Evaluation evaluation = judge(Outcome.ENDED, done("701"));

		assertThat(evaluation.verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
		assertThat(verdicts(evaluation)).containsExactly(TestVerdict.PASSED, TestVerdict.RUNTIME_ERROR,
				TestVerdict.NOT_RUN);
		assertThat(evaluation.tests().get(1).error()).isEqualTo("Your program ended before the test was finished");
	}

	@Test
	void additionalLinesDoNotCount() {
		Evaluation evaluation = judge(Outcome.ENDED, done("0"), done("702"), done("703"), done("701"));

		assertThat(evaluation.passedTests()).isEqualTo(2);
		assertThat(evaluation.tests()).hasSize(3);
	}

	@Test
	void afterATimeLimitNothingElseCounts() {
		Evaluation evaluation = judge(Outcome.ENDED, done("701"), "{\"verdict\":\"TIME_LIMIT\"}", done("703"));

		assertThat(evaluation.verdict()).isEqualTo(Verdict.TIME_LIMIT);
		assertThat(verdicts(evaluation)).containsExactly(TestVerdict.PASSED, TestVerdict.TIME_LIMIT,
				TestVerdict.NOT_RUN);
	}

	@Test
	void sandboxKnowsBetterThanTheProgramHowLongItTook() {
		assertThat(verdicts(judge(Outcome.TIME_LIMIT, done("701")))).containsExactly(TestVerdict.PASSED,
				TestVerdict.TIME_LIMIT, TestVerdict.NOT_RUN);
		assertThat(judge(Outcome.TIME_LIMIT, done("701"), done("702"), done("703")).verdict())
			.isEqualTo(Verdict.TIME_LIMIT);
	}

	@Test
	void compilerMessageIsShortenedAndCleaned() {
		Evaluation evaluation = judge(Outcome.COMPILE_ERROR, "Solution.java:1: \u0000\u001b[31merror\ud83c\n\tint",
				"x".repeat(5_000));

		assertThat(evaluation.verdict()).isEqualTo(Verdict.COMPILE_ERROR);
		assertThat(evaluation.compilerMessage()).startsWith("Solution.java:1: [31merror\n\tint\nxxx")
			.hasSize(4_000)
			.endsWith("x…");
		assertThat(verdicts(evaluation)).containsOnly(TestVerdict.NOT_RUN).hasSize(3);
		assertThat(judge(Outcome.COMPILE_ERROR, " ").compilerMessage()).isNotBlank();
	}

	/** Otherwise a program could write hidden tests where players read what the compiler says. */
	@Test
	void programCannotWriteTheCompilerMessage() {
		String line = "{\"verdict\":\"NO_SOLUTION\",\"error\":\"SECRET\",\"message\":\"SECRET\"}";

		assertThat(judge(Outcome.ENDED, line).compilerMessage())
			.startsWith("Your code needs the class Solution with this method: int f(int a, List<String> b)\n")
			.doesNotContain("SECRET");
		assertThat(judge(Outcome.ENDED, done("701"), line).verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
	}

	@Test
	void longTextsAreShortenedWithoutCuttingAnEmojiInHalf() {
		String emoji = "\"" + "x".repeat(996) + "🎮🎮🎮\"";
		TestOutcome outcome = judge(Outcome.ENDED,
				"{\"verdict\":\"DONE\",\"answer\":" + emoji + ",\"printed\":\"" + "y".repeat(9_000) + "\"}").tests()
			.getFirst();

		assertThat(outcome.answer()).endsWith("x🎮…").hasSizeLessThanOrEqualTo(1_000);
		assertThat(outcome.printed()).hasSize(2_000);
		assertThat(judge(Outcome.ENDED, "{\"verdict\":\"RUNTIME_ERROR\",\"error\":\"" + "z".repeat(9_000) + "\"}").tests()
			.getFirst()
			.error()).hasSize(500);
	}

	@ParameterizedTest
	@CsvSource({ "0.3, 0.30000000000000004, true", "0.3, 0.3001, false", "1000000000, 1000000000.1, true",
			"1000000000, 1000002000, false", "0, -0.0, true", "2, 2, true", "1, \"NaN\", false", "1, null, false" })
	void decimalNumbersMayDifferALittle(String expected, String answer, boolean right) {
		var method = new MethodSignature("f", "double", List.of(new Parameter("a", "int")));
		var question = new JudgedQuestion(1L, "q", 1, method, Duration.ofSeconds(1), "",
				List.of(new JudgedTest(1L, false, "[1]", expected)));

		assertThat(judge(question, Outcome.ENDED, done(answer)).passedTests()).isEqualTo(right ? 1 : 0);
	}

	@Test
	void largeNumbersAreComparedExactly() {
		var method = new MethodSignature("f", "long", List.of(new Parameter("a", "int")));
		var question = new JudgedQuestion(1L, "q", 1, method, Duration.ofSeconds(1), "",
				List.of(new JudgedTest(1L, false, "[1]", "9007199254740993")));

		assertThat(judge(question, Outcome.ENDED, done("9007199254740993")).passedTests()).isOne();
		assertThat(judge(question, Outcome.ENDED, done("9007199254740992")).passedTests()).isZero();
	}

	private static String done(String answer) {
		return "{\"verdict\":\"DONE\",\"millis\":3,\"answer\":" + answer + "}";
	}

	private Evaluation judge(Outcome outcome, String... lines) {
		var method = new MethodSignature("f", "int",
				List.of(new Parameter("a", "int"), new Parameter("b", "List<String>")));
		return judge(new JudgedQuestion(1L, "q", 1, method, Duration.ofSeconds(2), "",
				List.of(new JudgedTest(1L, false, "[1,  [\"a\\nb\"]]", "701"),
						new JudgedTest(2L, true, "[2, []]", "702"), new JudgedTest(3L, true, "[3, []]", "703"))),
				outcome, lines);
	}

	private Evaluation judge(JudgedQuestion question, Outcome outcome, String... lines) {
		CodeExecutor executor = new CodeExecutor() {

			@Override
			public Execution execute(Program program) {
				EvaluatorTest.this.received = program;
				return new Execution(outcome, String.join("\n", lines), 120, 40_000);
			}

			@Override
			public boolean isReady() {
				return true;
			}

		};
		return new Evaluator(executor, JsonMapper.shared()).evaluate("", question, question.tests());
	}

	private static List<TestVerdict> verdicts(Evaluation evaluation) {
		return evaluation.tests().stream().map(TestOutcome::verdict).toList();
	}

}
