package com.coderoyale;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import com.coderoyale.evaluation.service.CodeExecutor;

import org.springframework.util.FileSystemUtils;

/**
 * Runs code with the same runner as the real sandbox, but without any protection. Only for code
 * that we wrote ourselves. Code from players must never run here.
 */
public class LocalSandbox implements CodeExecutor {

	/** For a program that neither ends nor computes. */
	private static final Duration MAX_CLOCK_TIME = Duration.ofSeconds(60);

	private static final JavaCompiler COMPILER = ToolProvider.getSystemJavaCompiler();

	/** Shared, because finding all classes of Java takes about a second. */
	private static final StandardJavaFileManager FILES = COMPILER.getStandardFileManager(null, null, null);

	private static final Path RUNNER = compileRunner();

	private static Path compileRunner() {
		try {
			Path folder = Files.createTempDirectory("runner");
			Runtime.getRuntime().addShutdownHook(new Thread(() -> FileSystemUtils.deleteRecursively(folder.toFile())));
			String messages = compile(Path.of("../infra/judge0/runner/Runner.java"), folder);
			if (!messages.isEmpty()) {
				throw new IllegalStateException(messages);
			}
			return folder;
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	/** Returns what the compiler complains about, or an empty text. */
	private static synchronized String compile(Path file, Path folder) {
		StringWriter messages = new StringWriter();
		List<String> options = List.of("-proc:none", "-nowarn", "-classpath", folder.toString(), "-d",
				folder.toString());
		boolean compiled = COMPILER.getTask(messages, FILES, null, options, null, FILES.getJavaFileObjects(file))
			.call();
		return compiled ? "" : messages.toString().replace(file.toString(), "Solution.java");
	}

	@Override
	public Execution execute(Program program) {
		Path folder = null;
		try {
			folder = Files.createTempDirectory("solution");
			String messages = compile(Files.writeString(folder.resolve("Solution.java"), program.source()), folder);
			if (!messages.isEmpty()) {
				return new Execution(Outcome.COMPILE_ERROR, messages, null, null);
			}
			Path input = Files.writeString(folder.resolve("input"), program.input());
			Path output = folder.resolve("output");
			Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
					"-Xmx256m", "-Xss16m", "-XX:+UseSerialGC", "-cp", RUNNER.toString(), "-Dsolution=" + folder,
					"Runner")
				.redirectInput(input.toFile())
				.redirectOutput(output.toFile())
				.redirectError(ProcessBuilder.Redirect.DISCARD)
				.start();
			boolean ended = endsWithin(process, program.cpuLimit());
			process.destroyForcibly().waitFor();
			return new Execution(ended ? Outcome.ENDED : Outcome.TIME_LIMIT, Files.readString(output), 100, 40_000);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
		finally {
			if (folder != null) {
				FileSystemUtils.deleteRecursively(folder.toFile());
			}
		}
	}

	/**
	 * Counts computing time like the real sandbox. On a busy computer a program may wait for its
	 * turn, and that must not look like a slow program.
	 */
	private static boolean endsWithin(Process process, Duration cpuLimit) throws InterruptedException {
		long end = System.nanoTime() + MAX_CLOCK_TIME.toNanos();
		while (!process.waitFor(20, TimeUnit.MILLISECONDS)) {
			Duration used = process.info().totalCpuDuration().orElse(Duration.ZERO);
			if (used.compareTo(cpuLimit) >= 0 || System.nanoTime() >= end) {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean isReady() {
		return true;
	}

}
