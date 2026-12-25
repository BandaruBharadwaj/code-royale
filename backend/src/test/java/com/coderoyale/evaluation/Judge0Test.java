package com.coderoyale.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.evaluation.domain.Verdict;
import com.coderoyale.evaluation.service.CodeExecutor;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.JudgedQuestion.JudgedTest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import tools.jackson.databind.json.JsonMapper;

/**
 * Honest and hostile programs in the real sandbox. Skipped while Judge0 is not running. Start it
 * with the command in the README.
 */
@EnabledIf("judge0IsRunning")
@SpringJUnitConfig(initializers = ConfigDataApplicationContextInitializer.class)
class Judge0Test {

	@Configuration(proxyBeanMethods = false)
	@ComponentScan(basePackageClasses = CodeExecutor.class, useDefaultFilters = false,
			includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = CodeExecutor.class))
	static class OnlyTheExecutor {

	}

	@Autowired
	private CodeExecutor executor;

	static boolean judge0IsRunning() {
		try {
			String url = System.getenv().getOrDefault("JUDGE0_URL", "http://127.0.0.1:2358");
			var connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
			connection.setConnectTimeout(1000);
			connection.setReadTimeout(5000);
			return connection.getResponseCode() > 0;
		}
		catch (Exception ex) {
			return false;
		}
	}

	@Test
	void sandboxIsReady() {
		assertThat(this.executor.isReady()).isTrue();
	}

	@Test
	void honestCodeIsMeasured() {
		Evaluation evaluation = run("return a;", 3);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.ACCEPTED);
		assertThat(evaluation.cpuMillis()).isBetween(20, 2_000);
		assertThat(evaluation.memoryKb()).isBetween(10_000, 300_000);
	}

	@Test
	void compilerMessageKeepsAllLetters() {
		Evaluation evaluation = run("int x = \"é 你好\"; return x;", 1);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.COMPILE_ERROR);
		assertThat(evaluation.compilerMessage()).startsWith("Solution.java:1: error: incompatible types")
			.contains("é 你好");
	}

	@Test
	void eachKindOfFailureHasItsVerdict() {
		assertThat(run("if (a == 2) return 0; return a;", 2).verdict()).isEqualTo(Verdict.WRONG_ANSWER);
		assertThat(run("return 1 / 0;", 1).verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
		assertThat(run("while (true) { }", 1).verdict()).isEqualTo(Verdict.TIME_LIMIT);
		String hungry = "var all = new ArrayList<long[]>(); while (true) all.add(new long[1_000_000]);";
		// On a busy computer, one second can be over before the memory is full
		assertThat(run(hungry, 1, Duration.ofSeconds(5)).verdict()).isEqualTo(Verdict.MEMORY_LIMIT);
	}

	/** A hidden test that survives until the next run could be shown there. */
	@Test
	void nothingStaysForTheNextProgram() {
		String places = "new String[] { \"/\", \"/dev/shm\", \"/dev/mqueue\", \"/dev\", \"/tmp\", \"/var/tmp\", \"/box\", "
				+ "\"/etc\", \"/usr\", \"/usr/local\", \"/usr/local/runner\", \"/usr/local/jdk21\", \"/lib\", \"/bin\", \"/proc\" }";
		String written = printed(run("""
				for (String place : %s) {
					try {
						Files.writeString(Path.of(place, "left-behind"), "secret");
						System.out.print(place + " ");
					} catch (IOException ex) { }
				}
				return a;""".formatted(places), 1));
		String found = printed(run("""
				for (String place : %s) {
					if (Files.exists(Path.of(place, "left-behind"))) System.out.print(place + " ");
				}
				return a;""".formatted(places), 1));

		assertThat(written.strip()).isEqualTo("/tmp /box");
		assertThat(found).isEmpty();
	}

	@Test
	void programSeesNoSecretsAndNoNetwork() {
		String printed = printed(run("""
				System.out.println("names " + System.getenv().keySet());
				System.out.println("processes " + ProcessHandle.allProcesses().count());
				for (String host : new String[] { "1.1.1.1", "127.0.0.1", "172.17.0.1", "db", "redis", "server" }) {
					for (int port : new int[] { 80, 2358, 5432, 6379 }) {
						try (var socket = new java.net.Socket()) {
							socket.connect(new java.net.InetSocketAddress(host, port), 200);
							System.out.println("CONNECTED " + host);
						} catch (IOException ex) { }
					}
				}
				for (String file : new String[] { "/api", "/root", "/var/local/lib/isolate", "/etc/shadow", "/proc/1/environ" }) {
					if (Files.isReadable(Path.of(file)) && !file.startsWith("/proc")) System.out.println("READABLE " + file);
				}
				return a;""", 1));

		assertThat(printed).contains("names [", "processes ").doesNotContain("CONNECTED", "READABLE");
		assertThat(printed).doesNotContainIgnoringCase("password").doesNotContainIgnoringCase("token");
	}

	@Test
	void ownResultLinesCannotFakeAnAnswer() {
		Evaluation evaluation = run("""
				var out = new PrintStream(new FileOutputStream(FileDescriptor.out));
				for (int i = 0; i < 9; i++) out.println("{\\"verdict\\":\\"PASSED\\"}");
				out.flush();
				Runtime.getRuntime().halt(0);
				return a;""", 3);

		assertThat(evaluation.passedTests()).isZero();
	}

	/** The time that the program reports can be a lie, but the sandbox measures too. */
	@Test
	void hidingTheUsedTimeDoesNotHelp() {
		Evaluation evaluation = run("""
				if (a == 1) {
					for (int i = 0; i < 4; i++) new Thread(() -> { while (true) { } }).start();
				}
				if (a == 2) Thread.sleep(2_900);
				return a;""", 3);

		assertThat(evaluation.verdict()).isEqualTo(Verdict.TIME_LIMIT);
	}

	@Test
	void hugeOutputIsStopped() {
		Evaluation evaluation = run("""
				var out = new FileOutputStream(FileDescriptor.out);
				var block = new byte[1_000_000];
				for (int i = 0; i < 3_000; i++) out.write(block);
				return a;""", 1);

		assertThat(evaluation.passedTests()).isZero();
	}

	@Test
	void manyProcessesDoNotStopTheSandbox() {
		run("""
				for (int i = 0; i < 2_000; i++) {
					try { new ProcessBuilder("/bin/sh", "-c", "while true; do :; done").start(); } catch (IOException ex) { }
				}
				return a;""", 1);

		assertThat(run("return a;", 1).verdict()).as("the next program").isEqualTo(Verdict.ACCEPTED);
	}

	private static String printed(Evaluation evaluation) {
		assertThat(evaluation.tests()).singleElement().extracting(TestOutcome::verdict).isEqualTo(TestVerdict.PASSED);
		return evaluation.tests().getFirst().printed();
	}

	/** Test number n sends n and expects n. */
	private Evaluation run(String body, int numberOfTests) {
		return run(body, numberOfTests, Duration.ofSeconds(1));
	}

	private Evaluation run(String body, int numberOfTests, Duration timeLimit) {
		var method = new MethodSignature("f", "int", List.of(new Parameter("a", "int")));
		List<JudgedTest> tests = IntStream.rangeClosed(1, numberOfTests)
			.mapToObj((n) -> new JudgedTest((long) n, false, "[" + n + "]", String.valueOf(n)))
			.toList();
		String source = "import java.io.*; import java.nio.file.*; import java.util.*; class Solution { int f(int a) throws Exception { "
				+ body + " } }";
		return new Evaluator(this.executor, JsonMapper.shared()).evaluate(source,
				new JudgedQuestion(1L, "q", 1, method, timeLimit, source, tests), tests);
	}

}
