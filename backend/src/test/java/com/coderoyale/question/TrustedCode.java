package com.coderoyale.question;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import com.coderoyale.question.service.QuestionDraft;
import com.coderoyale.question.service.QuestionDraft.TestDraft;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Compiles and runs solutions that we wrote ourselves, to check our questions. Only for tests:
 * code from players must never run here, but in the sandbox.
 */
final class TrustedCode {

	private static final JsonMapper JSON = JsonMapper.shared();

	private static final JavaCompiler COMPILER = ToolProvider.getSystemJavaCompiler();

	/** Shared, because finding all classes of Java takes about a second. */
	private static final StandardJavaFileManager FILES = COMPILER.getStandardFileManager(null, null, null);

	private final Method method;

	private final Object solution;

	private TrustedCode(Method method, Object solution) {
		this.method = method;
		this.solution = solution;
	}

	static TrustedCode compile(Path folder, String source, String methodName) throws Exception {
		Path file = Files.writeString(folder.resolve("Solution.java"), source);
		StringWriter messages = new StringWriter();
		List<String> options = List.of("-proc:none", "-classpath", folder.toString(), "-d", folder.toString());
		boolean compiled = COMPILER.getTask(messages, FILES, null, options, null, FILES.getJavaFileObjects(file))
			.call();
		assertThat(compiled).as(messages.toString()).isTrue();
		Class<?> type = load(folder);
		var constructor = type.getDeclaredConstructor();
		constructor.setAccessible(true);
		Method method = Arrays.stream(type.getDeclaredMethods())
			.filter((each) -> each.getName().equals(methodName))
			.findFirst()
			.orElseThrow();
		method.setAccessible(true);
		return new TrustedCode(method, constructor.newInstance());
	}

	private static Class<?> load(Path folder) throws IOException, ClassNotFoundException {
		try (var classes = new URLClassLoader(new URL[] { folder.toUri().toURL() }, null)) {
			return classes.loadClass("Solution");
		}
	}

	/** The positions of the tests that it does not pass in time, starting at 1. */
	List<Integer> failedTests(QuestionDraft question) {
		return IntStream.rangeClosed(1, question.tests().size())
			.filter((position) -> !passes(question.tests().get(position - 1),
					Duration.ofMillis(question.timeLimitMs())))
			.boxed()
			.toList();
	}

	private boolean passes(TestDraft test, Duration timeLimit) {
		var run = CompletableFuture.supplyAsync(() -> answer(test));
		try {
			return JSON.readTree(test.expected()).equals(run.get(timeLimit.toMillis(), TimeUnit.MILLISECONDS));
		}
		catch (ExecutionException | TimeoutException ex) {
			return false;
		}
		catch (InterruptedException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private JsonNode answer(TestDraft test) {
		JsonNode values = JSON.readTree(test.arguments());
		Object[] arguments = new Object[this.method.getParameterCount()];
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = JSON.convertValue(values.get(i),
					JSON.constructType(this.method.getGenericParameterTypes()[i]));
		}
		try {
			// Written and read again, because 5 as a long and 5 as an int look the same in JSON
			return JSON.readTree(JSON.writeValueAsString(this.method.invoke(this.solution, arguments)));
		}
		catch (ReflectiveOperationException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
