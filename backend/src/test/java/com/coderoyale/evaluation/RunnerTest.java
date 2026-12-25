package com.coderoyale.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import com.coderoyale.LocalSandbox;
import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.evaluation.domain.Verdict;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.domain.ValueType;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.JudgedQuestion.JudgedTest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.databind.json.JsonMapper;

/** The program that calls the player's method, with typical code of honest players. */
class RunnerTest {

	private static final Evaluator EVALUATOR = new Evaluator(new LocalSandbox(), JsonMapper.shared());

	/** Goes into the method and comes out again. */
	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			int           | [2147483647, -2147483648, 0]
			long          | [9223372036854775807, -9223372036854775808]
			double        | [0.1, -2.5e-7, 3, 1e300]
			boolean       | [true, false]
			String        | ["", "a \\"b\\" \\\\ c", "line\\nline\\ttab", "é ₹ 你好 🎮", "[1, 2]", "\\u0001", "\\u2028"]
			int[]         | [[], [1, -2, 3]]
			String[]      | [[], ["a", "b, c]", ""]]
			int[][]       | [[], [[1], [], [2, 3]]]
			List<Integer> | [[], [1000, 2]]
			List<String>  | [[], ["x", "y"]]
			""")
	void everyTypeArrivesAndReturnsUnchanged(String type, String values) {
		List<JudgedTest> tests = JsonMapper.shared()
			.readTree(values)
			.valueStream()
			.map((value) -> new JudgedTest(1L, false, "[" + value + "]", value.toString()))
			.toList();

		Evaluation evaluation = run("import java.util.*; class Solution { " + type + " f(" + type + " a) { return a; } }",
				type, type, tests);

		assertThat(evaluation.tests()).allMatch(TestOutcome::passed);
		assertThat(evaluation.verdict()).isEqualTo(Verdict.ACCEPTED);
	}

	@ParameterizedTest
	@EnumSource
	void starterCodeRunsForEveryType(ValueType type) {
		var method = new MethodSignature("f", type.getJavaName(), List.of(new Parameter("a", "int")));

		TestOutcome outcome = run(method.toStarterCode(), type.getJavaName(), "int",
				List.of(new JudgedTest(1L, false, "[1]", "77")))
			.tests()
			.getFirst();

		assertThat(outcome.verdict()).isEqualTo(TestVerdict.WRONG_ANSWER);
		assertThat(outcome.answer()).isIn("0", "0.0", "false", "\"\"", "[]");
	}

	@Test
	void exceptionsShowTheirLine() {
		Evaluation evaluation = run("""
				class Solution {
					int f(int a) {
						if (a == 2) {
							return help(0);
						}
						return a;
					}
					int help(int zero) {
						return 1 / zero;
					}
				}""", 3);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
		assertThat(verdicts(evaluation)).containsExactly(TestVerdict.PASSED, TestVerdict.RUNTIME_ERROR,
				TestVerdict.PASSED);
		assertThat(evaluation.tests().get(1).error()).isEqualTo("ArithmeticException: / by zero (line 9)");
	}

	@Test
	void printedTextStaysWithItsTest() {
		Evaluation evaluation = run(method("""
				System.out.println("out " + a);
				System.err.print("err 🎮");
				return a;"""), 2);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.ACCEPTED);
		assertThat(evaluation.tests()).extracting(TestOutcome::printed).containsExactly("out 1\nerr 🎮", "out 2\nerr 🎮");
	}

	@Test
	void printingWithoutEndIsCutOff() {
		Evaluation evaluation = run(method("for (int i = 0; i < 200_000; i++) System.out.println(i); return a;"), 1);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.ACCEPTED);
		assertThat(evaluation.tests().getFirst().printed()).hasSize(2_000).startsWith("0\n1\n2").endsWith("…");
	}

	@Test
	void endlessLoopStopsTheProgramButKeepsEarlierResults() {
		Evaluation evaluation = run(method("while (a == 2) { } return a;"), 4);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.TIME_LIMIT);
		assertThat(verdicts(evaluation)).containsExactly(TestVerdict.PASSED, TestVerdict.TIME_LIMIT,
				TestVerdict.NOT_RUN, TestVerdict.NOT_RUN);
	}

	/** The runner itself stops it. If only the sandbox did, the printed text would be lost. */
	@Test
	void waitingWithoutEndIsStoppedToo() {
		Evaluation evaluation = run(method("System.out.print(\"before\"); Thread.sleep(60_000); return a;"), 1);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.TIME_LIMIT);
		assertThat(evaluation.tests().getFirst().printed()).isEqualTo("before");
	}

	@Test
	void endlessRecursionIsAnError() {
		Evaluation evaluation = run(method("return a == 1 ? f(a) + 1 : a;"), 2);

		assertThat(verdicts(evaluation)).containsExactly(TestVerdict.RUNTIME_ERROR, TestVerdict.PASSED);
		assertThat(evaluation.tests().getFirst().error()).startsWith("StackOverflowError (line ");
	}

	@Test
	void deepRecursionWorks() {
		assertThat(run("class Solution { int f(int a) { return deep(50_000) + a; } "
				+ "int deep(int n) { return n == 0 ? 0 : deep(n - 1); } }", 1)
			.verdict()).isEqualTo(Verdict.ACCEPTED);
	}

	@Test
	void usingTooMuchMemoryIsReported() {
		Evaluation evaluation = run(method("""
				if (a == 1) {
					var all = new java.util.ArrayList<long[]>();
					while (true) all.add(new long[1_000_000]);
				}
				return a;"""), 2);

		assertThat(verdicts(evaluation)).containsExactly(TestVerdict.MEMORY_LIMIT, TestVerdict.PASSED);
	}

	@Test
	void endingTheProgramIsAnError() {
		Evaluation evaluation = run(method("if (a == 2) System.exit(0); return a;"), 3);

		assertThat(verdicts(evaluation)).containsExactly(TestVerdict.PASSED, TestVerdict.RUNTIME_ERROR,
				TestVerdict.NOT_RUN);
	}

	@Test
	void staticFieldsStartFreshInEveryTest() {
		assertThat(run("class Solution { static int calls; int f(int a) { return a + calls++; } }", 3).verdict())
			.isEqualTo(Verdict.ACCEPTED);
	}

	@Test
	void helperClassesAndStaticMethodsWork() {
		assertThat(run("record Pair(int a) { } public class Solution { static int f(int a) { return new Pair(a).a(); } }",
				1)
			.verdict()).isEqualTo(Verdict.ACCEPTED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "class Other { }", "class Solution { }", "class Solution { int g(int a) { return a; } }",
			"class Solution { long f(int a) { return a; } }", "class Solution { int f(long a) { return 1; } }",
			"class Solution { Solution(int x) { } int f(int a) { return a; } }",
			"package mine; class Solution { int f(int a) { return a; } }", "interface Solution { int f(int a); }" })
	void changedMethodIsExplained(String code) {
		Evaluation evaluation = run(code, 2);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.COMPILE_ERROR);
		assertThat(evaluation.compilerMessage()).contains("needs the class Solution with this method: int f(int a)");
	}

	@Test
	void compilerNamesTheLine() {
		Evaluation evaluation = run("class Solution {\n\tint f(int a) {\n\t\treturn \"é\";\n\t}\n}", 1);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.COMPILE_ERROR);
		assertThat(evaluation.compilerMessage()).startsWith("Solution.java:3: error: incompatible types")
			.contains("return \"é\";");
	}

	@ParameterizedTest
	@CsvSource({ "null, null", "java.util.Arrays.asList(1; null; 2), '[1,null,2]'" })
	void missingValuesAreWrongAnswers(String answer, String shown) {
		TestOutcome outcome = run("import java.util.*; class Solution { List<Integer> f(int a) { return "
				+ answer.replace(';', ',') + "; } }", "List<Integer>", "int",
				List.of(new JudgedTest(1L, false, "[1]", "[1]")))
			.tests()
			.getFirst();

		assertThat(outcome.verdict()).isEqualTo(TestVerdict.WRONG_ANSWER);
		assertThat(outcome.answer()).isEqualTo(shown);
	}

	private static String method(String body) {
		return "class Solution { int f(int a) throws Exception { " + body + " } }";
	}

	/** Test number n sends n and expects n. */
	private static Evaluation run(String source, int numberOfTests) {
		return run(source, "int", "int",
				IntStream.rangeClosed(1, numberOfTests)
					.mapToObj((n) -> new JudgedTest((long) n, false, "[" + n + "]", String.valueOf(n)))
					.toList());
	}

	private static Evaluation run(String source, String returnType, String parameterType, List<JudgedTest> tests) {
		var method = new MethodSignature("f", returnType, List.of(new Parameter("a", parameterType)));
		return EVALUATOR.evaluate(source,
				new JudgedQuestion(1L, "q", 1, method, Duration.ofSeconds(1), source, tests), tests);
	}

	private static List<TestVerdict> verdicts(Evaluation evaluation) {
		return evaluation.tests().stream().map(TestOutcome::verdict).toList();
	}

}
