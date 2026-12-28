package com.coderoyale.question;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.coderoyale.LocalSandbox;
import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.JudgedQuestion.JudgedTest;
import com.coderoyale.question.service.QuestionDraft;
import com.coderoyale.question.service.QuestionDraft.TestDraft;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import tools.jackson.databind.json.JsonMapper;

/**
 * Really solves the questions that come with the program. A question is only fair if our
 * solution passes every test and typical wrong solutions do not.
 */
class FirstQuestionsTest {

	private static final Path QUESTIONS = Path.of("src/main/resources/questions");

	private static final Path WRONG_SOLUTIONS = Path.of("src/test/resources/wrong-solutions");

	private static final Path COMPUTER = Path.of("src/main/resources/computer");

	private static final Evaluator EVALUATOR = new Evaluator(new LocalSandbox(), JsonMapper.shared());

	static List<QuestionDraft> questions() throws IOException {
		Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
		List<QuestionDraft> questions = new ArrayList<>();
		for (Path file : list(QUESTIONS)) {
			questions.add(JsonMapper.shared().convertValue(yaml.load(Files.readString(file)), QuestionDraft.class));
			assertThat(file).hasFileName(questions.getLast().slug() + ".yaml");
		}
		return questions;
	}

	static List<WrongSolution> wrongSolutions() throws IOException {
		List<WrongSolution> all = new ArrayList<>();
		for (QuestionDraft question : questions()) {
			List<Path> files = list(WRONG_SOLUTIONS.resolve(question.slug()));
			assertThat(files).as(question.slug()).hasSizeGreaterThanOrEqualTo(2);
			files.forEach((file) -> all.add(new WrongSolution(question, file)));
		}
		return all;
	}

	@Test
	void everyDifficultyHasQuestions() throws IOException {
		assertThat(questions()).hasSize(12).extracting(QuestionDraft::difficulty).contains(Difficulty.values());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("questions")
	void questionIsComplete(QuestionDraft question) {
		try (var validation = Validation.buildDefaultValidatorFactory()) {
			assertThat(validation.getValidator().validate(question)).isEmpty();
		}
		assertThat(question.tests()).extracting(TestDraft::hidden)
			.containsExactly(false, false, false, true, true, true, true, true, true, true);
		assertThat(question.tests()).doesNotHaveDuplicates();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("questions")
	void ourSolutionPassesEveryTest(QuestionDraft question) {
		assertThat(failedTests(question, question.referenceSolution())).isEmpty();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("questions")
	void starterCodeCompilesButSolvesNothing(QuestionDraft question) {
		List<Integer> failed = failedTests(question, method(question).toStarterCode());

		// Public tests must show that something is missing
		assertThat(failed).containsAnyOf(1, 2, 3);
		assertThat(failed).anyMatch((position) -> question.tests().get(position - 1).hidden());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("wrongSolutions")
	void wrongSolutionFails(WrongSolution wrong) throws IOException {
		List<Integer> failed = failedTests(wrong.question(), Files.readString(wrong.file()));

		assertThat(failed).isNotEmpty().hasSizeLessThan(wrong.question().tests().size());
		assertThat(failed).as("found by a hidden test")
			.anyMatch((position) -> wrong.question().tests().get(position - 1).hidden());
	}

	/** Players see these programs after a battle, so they must be what they claim to be. */
	@ParameterizedTest(name = "{0}")
	@MethodSource("questions")
	void computerFailsAtFirstAndSolvesItLater(QuestionDraft question) throws IOException {
		String firstTry = Files.readString(COMPUTER.resolve(question.slug()).resolve("first-try.java"));
		String solution = Files.readString(COMPUTER.resolve(question.slug()).resolve("solution.java"));

		assertThat(failedTests(question, firstTry)).isNotEmpty().hasSizeLessThan(question.tests().size());
		assertThat(failedTests(question, solution)).isEmpty();
		assertThat(solution).isNotEqualTo(question.referenceSolution());
	}

	@Test
	void computerHasNoProgramsForUnknownQuestions() throws IOException {
		assertThat(list(COMPUTER)).extracting((folder) -> folder.getFileName().toString())
			.containsExactlyInAnyOrderElementsOf(questions().stream().map(QuestionDraft::slug).toList());
	}

	/** The positions of the tests that it does not pass, starting at 1. */
	private static List<Integer> failedTests(QuestionDraft question, String source) {
		List<JudgedTest> tests = question.tests()
			.stream()
			.map((test) -> new JudgedTest(0L, test.hidden(), test.arguments(), test.expected()))
			.toList();
		Evaluation evaluation = EVALUATOR.evaluate(source, new JudgedQuestion(0L, question.slug(), 1, method(question),
				Duration.ofMillis(question.timeLimitMs()), question.referenceSolution(), tests), tests);
		assertThat(evaluation.compilerMessage()).isNull();
		return IntStream.rangeClosed(1, tests.size())
			.filter((position) -> !evaluation.tests().get(position - 1).passed())
			.boxed()
			.toList();
	}

	private static MethodSignature method(QuestionDraft question) {
		return new MethodSignature(question.methodName(), question.returnType(),
				question.parameters().stream().map((each) -> new Parameter(each.name(), each.type())).toList());
	}

	private static List<Path> list(Path folder) throws IOException {
		try (Stream<Path> files = Files.list(folder)) {
			return files.sorted().toList();
		}
	}

	record WrongSolution(QuestionDraft question, Path file) {

		@Override
		public String toString() {
			return this.question.slug() + ": " + this.file.getFileName();
		}

	}

}
