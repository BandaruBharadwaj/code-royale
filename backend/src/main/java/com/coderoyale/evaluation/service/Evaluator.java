package com.coderoyale.evaluation.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.evaluation.service.CodeExecutor.Execution;
import com.coderoyale.evaluation.service.CodeExecutor.Outcome;
import com.coderoyale.evaluation.service.CodeExecutor.Program;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.domain.ValueType;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.JudgedQuestion.JudgedTest;

import org.springframework.stereotype.Service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Decides which tests a solution passes. The sandbox gets only the inputs, and the comparison with
 * the right answers happens here. The output comes from a program that nobody trusts, so every
 * line of it may be broken or a lie. A lie cannot help: it would have to contain the right answer.
 */
@Service
public class Evaluator {

	/** One program runs all tests, so it gets more time than a single test. */
	private static final int TIME_FOR_ALL_TESTS = 3;

	private static final Duration TIME_TO_START = Duration.ofSeconds(2);

	/** The highest limit that Judge0 allows. */
	private static final Duration MAX_CPU_TIME = Duration.ofSeconds(15);

	private static final int COMPILER_MESSAGE_LENGTH = 4_000;

	private static final int ANSWER_LENGTH = 1_000;

	private static final int PRINTED_LENGTH = 2_000;

	private static final int ERROR_LENGTH = 500;

	private static final double DOUBLE_TOLERANCE = 1e-6;

	private final CodeExecutor executor;

	private final JsonMapper json;

	public Evaluator(CodeExecutor executor, JsonMapper json) {
		this.executor = executor;
		this.json = json;
	}

	/**
	 * @param tests all tests of the question or only the public ones
	 * @throws SandboxUnavailableException if the sandbox fails
	 */
	public Evaluation evaluate(String source, JudgedQuestion question, List<JudgedTest> tests) {
		Duration limit = question.timeLimit().multipliedBy(TIME_FOR_ALL_TESTS).plus(TIME_TO_START);
		Execution execution = this.executor.execute(new Program(source, input(question, tests),
				(limit.compareTo(MAX_CPU_TIME) > 0) ? MAX_CPU_TIME : limit));
		if (execution.outcome() == Outcome.COMPILE_ERROR) {
			String message = clean(execution.output(), COMPILER_MESSAGE_LENGTH);
			return Evaluation.compileError(message.isBlank() ? "The compiler stopped without a message." : message,
					tests.size());
		}
		Iterator<String> lines = execution.output().lines().iterator();
		List<TestOutcome> outcomes = new ArrayList<>();
		boolean stopped = false;
		for (JudgedTest test : tests) {
			TestOutcome outcome = TestOutcome.of(TestVerdict.NOT_RUN);
			if (!stopped && lines.hasNext()) {
				JsonNode line = parse(lines.next());
				if (outcomes.isEmpty() && line.path("verdict").asString("").equals("NO_SOLUTION")) {
					return Evaluation.compileError(howToStart(question.method()), tests.size());
				}
				outcome = judge(line, test, question.method());
				stopped = outcome.verdict() == TestVerdict.TIME_LIMIT;
			}
			else if (!stopped) {
				outcome = (execution.outcome() == Outcome.TIME_LIMIT) ? TestOutcome.of(TestVerdict.TIME_LIMIT)
						: failed(TestVerdict.RUNTIME_ERROR, "Your program ended before the test was finished", null);
				stopped = true;
			}
			outcomes.add(outcome);
		}
		if (execution.outcome() == Outcome.TIME_LIMIT && !stopped) {
			// Every test looks finished, but the program used more time than it admits
			outcomes.set(outcomes.size() - 1, TestOutcome.of(TestVerdict.TIME_LIMIT));
		}
		return Evaluation.of(outcomes, execution.cpuMillis(), execution.memoryKb());
	}

	private String input(JudgedQuestion question, List<JudgedTest> tests) {
		MethodSignature method = question.method();
		String task = this.json.writeValueAsString(List.of(method.name(), method.returnType(),
				method.parameters().stream().map(Parameter::type).toList(), question.timeLimit().toMillis()));
		// Read and written again, so that every test surely fits on one line
		return tests.stream()
			.map((test) -> this.json.readTree(test.input()).toString())
			.collect(Collectors.joining("\n", task + "\n", "\n"));
	}

	private JsonNode parse(String line) {
		try {
			return this.json.readTree(line);
		}
		catch (JacksonException ex) {
			return this.json.missingNode();
		}
	}

	private TestOutcome judge(JsonNode line, JudgedTest test, MethodSignature method) {
		String printed = clean(line.path("printed").asString(""), PRINTED_LENGTH);
		return switch (line.path("verdict").asString("")) {
			case "DONE" -> {
				JsonNode answer = line.path("answer");
				boolean right = isRight(method.returnType(), this.json.readTree(test.expected()), answer);
				int millis = Math.clamp(line.path("millis").asLong(0), 0, 60_000);
				yield new TestOutcome(right ? TestVerdict.PASSED : TestVerdict.WRONG_ANSWER,
						clean(answer.toString(), ANSWER_LENGTH), printed, null, millis);
			}
			case "TIME_LIMIT" -> failed(TestVerdict.TIME_LIMIT, null, printed);
			case "MEMORY_LIMIT" -> failed(TestVerdict.MEMORY_LIMIT, null, printed);
			default -> failed(TestVerdict.RUNTIME_ERROR, clean(line.path("error").asString(""), ERROR_LENGTH), printed);
		};
	}

	private static TestOutcome failed(TestVerdict verdict, String error, String printed) {
		return new TestOutcome(verdict, null, printed, error, null);
	}

	/** Computers calculate with decimal numbers only approximately, so tiny differences are fine. */
	private static boolean isRight(String returnType, JsonNode expected, JsonNode answer) {
		if (!returnType.equals(ValueType.DOUBLE.getJavaName())) {
			return expected.equals(answer);
		}
		double right = expected.asDouble();
		return answer.isNumber()
				&& Math.abs(answer.asDouble() - right) <= DOUBLE_TOLERANCE * Math.max(1, Math.abs(right));
	}

	private static String howToStart(MethodSignature method) {
		String parameters = method.parameters()
			.stream()
			.map((parameter) -> parameter.type() + " " + parameter.name())
			.collect(Collectors.joining(", "));
		return "Your code needs the class Solution with this method: %s %s(%s)\nUse \"Start over\" to see the code that you began with."
			.formatted(method.returnType(), method.name(), parameters);
	}

	/** Removes what neither PostgreSQL nor a browser can show. */
	private static String clean(String text, int maxLength) {
		String clean = text.replaceAll("[\\p{Cs}\\p{Cc}&&[^\\n\\t]]", "").strip();
		if (clean.length() <= maxLength) {
			return clean;
		}
		int end = Character.isHighSurrogate(clean.charAt(maxLength - 2)) ? maxLength - 2 : maxLength - 1;
		return clean.substring(0, end) + "…";
	}

}
