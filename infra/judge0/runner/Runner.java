import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Runs inside the sandbox and calls the player's method once for every test.
 *
 * <p>
 * Input, one JSON list per line: first {@code ["name", "return type", ["parameter type"],
 * milliseconds per test]}, then the arguments of each test. Output: one JSON object per test. The
 * backend knows the right answers, this program does not.
 *
 * <p>
 * Nothing here protects against dishonest code: it shares this program's memory. So the backend
 * must not trust the output, and it must not show it if the input contained hidden tests.
 */
public final class Runner {

	/** Longer than any right answer can be. */
	private static final int LONGEST_ANSWER = 300_000;

	private static final int LONGEST_PRINT = 8_000;

	/** For code that sleeps or waits instead of computing. */
	private static final int CLOCK_TIME_FACTOR = 3;

	public static void main(String[] args) throws Exception {
		var results = new PrintStream(new FileOutputStream(FileDescriptor.out), false, StandardCharsets.UTF_8);
		try {
			List<String> lines = new String(System.in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
			System.setIn(InputStream.nullInputStream());
			List<?> task = (List<?>) new JsonReader(lines.get(0)).read();
			long limit = Long.parseLong(task.get(3).toString());
			boolean goOn = true;
			for (int i = 1; goOn && i < lines.size(); i++) {
				var test = new Test(task, lines.get(i));
				goOn = test.run(limit);
				results.println(test.result);
				results.flush();
			}
		}
		catch (OutOfMemoryError ex) {
			results.println("{\"verdict\":\"MEMORY_LIMIT\"}");
			results.flush();
		}
		// Not exit(), because that would wait for threads that the player started
		Runtime.getRuntime().halt(0);
	}

	/** One call of the player's method. */
	private static final class Test implements Runnable {

		private final List<?> task;

		private final String input;

		private final LimitedOutput printed = new LimitedOutput();

		private volatile String result = "{\"verdict\":\"RUNTIME_ERROR\"}";

		private volatile boolean goOn = true;

		Test(List<?> task, String input) {
			this.task = task;
			this.input = input;
		}

		/** Returns whether the next test can run too. */
		boolean run(long limit) throws InterruptedException {
			var output = new PrintStream(this.printed, true, StandardCharsets.UTF_8);
			System.setOut(output);
			System.setErr(output);
			var thread = new Thread(this, "solution");
			thread.setDaemon(true);
			long start = System.nanoTime();
			long cpuAtStart = cpuMillis();
			thread.start();
			thread.join(limit);
			// On a busy computer a program may wait for its turn. That is not the player's fault.
			while (thread.isAlive() && cpuMillis() - cpuAtStart < limit
					&& (System.nanoTime() - start) / 1_000_000 < limit * CLOCK_TIME_FACTOR) {
				thread.join(10);
			}
			if (thread.isAlive()) {
				this.result = "{\"verdict\":\"TIME_LIMIT\",\"printed\":" + JsonWriter.write(this.printed.toString()) + "}";
				return false;
			}
			return this.goOn;
		}

		@Override
		public void run() {
			long start = System.nanoTime();
			try {
				Object answer = solve();
				long millis = (System.nanoTime() - start) / 1_000_000;
				this.result = "{\"verdict\":\"DONE\",\"millis\":" + millis + ",\"answer\":" + JsonWriter.write(answer)
						+ ",\"printed\":" + JsonWriter.write(this.printed.toString()) + "}";
			}
			catch (NoSolutionException ex) {
				this.result = "{\"verdict\":\"NO_SOLUTION\"}";
				this.goOn = false;
			}
			catch (OutOfMemoryError ex) {
				this.result = "{\"verdict\":\"MEMORY_LIMIT\"}";
			}
			catch (Throwable ex) {
				this.result = "{\"verdict\":\"RUNTIME_ERROR\",\"error\":" + JsonWriter.write(describe(ex)) + ",\"printed\":"
						+ JsonWriter.write(this.printed.toString()) + "}";
			}
		}

		private Object solve() throws Throwable {
			Method method = findMethod();
			List<?> values = (List<?>) new JsonReader(this.input).read();
			Object[] arguments = new Object[values.size()];
			for (int i = 0; i < arguments.length; i++) {
				arguments[i] = convert(values.get(i), method.getParameterTypes()[i], typeName(i));
			}
			try {
				Object solution = null;
				if (!java.lang.reflect.Modifier.isStatic(method.getModifiers())) {
					var constructor = method.getDeclaringClass().getDeclaredConstructor();
					constructor.setAccessible(true);
					solution = constructor.newInstance();
				}
				return method.invoke(solution, arguments);
			}
			catch (NoSuchMethodException | InstantiationException ex) {
				throw new NoSolutionException();
			}
			catch (InvocationTargetException ex) {
				throw ex.getCause();
			}
		}

		/** Loads the class again for every test, so that static fields do not carry anything over. */
		private Method findMethod() throws Exception {
			Class<?> solution;
			try {
				URL[] folder = { new File(System.getProperty("solution", ".")).toURI().toURL() };
				var loader = new URLClassLoader(folder, ClassLoader.getPlatformClassLoader());
				solution = Class.forName("Solution", false, loader);
			}
			catch (ClassNotFoundException | NoClassDefFoundError ex) {
				throw new NoSolutionException();
			}
			for (Method method : solution.getDeclaredMethods()) {
				if (method.getName().equals(this.task.get(0)) && hasRightTypes(method)) {
					method.setAccessible(true);
					return method;
				}
			}
			throw new NoSolutionException();
		}

		private boolean hasRightTypes(Method method) {
			List<?> expected = (List<?>) this.task.get(2);
			List<String> actual = Arrays.stream(method.getParameterTypes()).map(Class::getSimpleName).toList();
			return actual.equals(expected.stream().map((type) -> withoutGenerics(type.toString())).toList())
					&& method.getReturnType().getSimpleName().equals(withoutGenerics(this.task.get(1).toString()));
		}

		private static String withoutGenerics(String type) {
			return type.replaceAll("<.*", "");
		}

		private String typeName(int parameter) {
			return ((List<?>) this.task.get(2)).get(parameter).toString();
		}

	}

	private static final class NoSolutionException extends Exception {

	}

	private static long cpuMillis() {
		return ProcessHandle.current().info().totalCpuDuration().orElse(Duration.ZERO).toMillis();
	}

	/** Turns "[1, 2]" into an int[], a List of Integer and so on. */
	private static Object convert(Object value, Class<?> type, String typeName) {
		if (type.isArray()) {
			List<?> values = (List<?>) value;
			Object array = Array.newInstance(type.getComponentType(), values.size());
			for (int i = 0; i < values.size(); i++) {
				Array.set(array, i, convert(values.get(i), type.getComponentType(), ""));
			}
			return array;
		}
		if (value instanceof List<?> values) {
			List<Object> list = new ArrayList<>();
			for (Object each : values) {
				list.add(typeName.equals("List<Integer>") ? Integer.valueOf(each.toString()) : each);
			}
			return list;
		}
		if (type == int.class) {
			return Integer.valueOf(value.toString());
		}
		if (type == long.class) {
			return Long.valueOf(value.toString());
		}
		if (type == double.class) {
			return Double.valueOf(value.toString());
		}
		return value;
	}

	/** For example "ArithmeticException: / by zero (line 7)". */
	private static String describe(Throwable error) {
		String text = error.getClass().getSimpleName();
		try {
			if (error.getMessage() != null) {
				text += ": " + error.getMessage();
			}
		}
		catch (Throwable ex) {
			// The player's own exception can have a broken message
		}
		for (StackTraceElement step : error.getStackTrace()) {
			if ("Solution.java".equals(step.getFileName())) {
				return text + " (line " + step.getLineNumber() + ")";
			}
		}
		return text;
	}

	/** Keeps the beginning of what the player prints. */
	private static final class LimitedOutput extends ByteArrayOutputStream {

		@Override
		public synchronized void write(int value) {
			if (size() < LONGEST_PRINT) {
				super.write(value);
			}
		}

		@Override
		public synchronized void write(byte[] bytes, int offset, int length) {
			super.write(bytes, offset, Math.min(length, LONGEST_PRINT - size()));
		}

		@Override
		public synchronized String toString() {
			return toString(StandardCharsets.UTF_8);
		}

	}

	/** Reads lists, texts, numbers and booleans. Numbers stay as they are written. */
	private static final class JsonReader {

		private final String json;

		private int position;

		JsonReader(String json) {
			this.json = json;
		}

		Object read() {
			skipSpaces();
			char first = this.json.charAt(this.position);
			if (first == '[') {
				return readList();
			}
			if (first == '"') {
				return readText();
			}
			int start = this.position;
			while (this.position < this.json.length() && ",] ".indexOf(this.json.charAt(this.position)) < 0) {
				this.position++;
			}
			String word = this.json.substring(start, this.position);
			return switch (word) {
				case "true" -> true;
				case "false" -> false;
				default -> new StringBuilder(word);
			};
		}

		private List<Object> readList() {
			List<Object> values = new ArrayList<>();
			this.position++;
			skipSpaces();
			while (this.json.charAt(this.position) != ']') {
				values.add(read());
				skipSpaces();
				if (this.json.charAt(this.position) == ',') {
					this.position++;
				}
				skipSpaces();
			}
			this.position++;
			return values;
		}

		private String readText() {
			var text = new StringBuilder();
			for (this.position++; this.json.charAt(this.position) != '"'; this.position++) {
				char next = this.json.charAt(this.position);
				if (next != '\\') {
					text.append(next);
					continue;
				}
				char escaped = this.json.charAt(++this.position);
				switch (escaped) {
					case 'n' -> text.append('\n');
					case 't' -> text.append('\t');
					case 'r' -> text.append('\r');
					case 'b' -> text.append('\b');
					case 'f' -> text.append('\f');
					case 'u' -> {
						text.append((char) Integer.parseInt(this.json, this.position + 1, this.position + 5, 16));
						this.position += 4;
					}
					default -> text.append(escaped);
				}
			}
			this.position++;
			return text.toString();
		}

		private void skipSpaces() {
			while (this.json.charAt(this.position) == ' ') {
				this.position++;
			}
		}

	}

	private static final class JsonWriter {

		private final StringBuilder json = new StringBuilder();

		static String write(Object value) {
			var writer = new JsonWriter();
			writer.add(value);
			return writer.isTooLong() ? "\"(too long)\"" : writer.json.toString();
		}

		private boolean isTooLong() {
			return this.json.length() > LONGEST_ANSWER;
		}

		private void add(Object value) {
			if (value instanceof Iterable<?> values) {
				String separator = "[";
				for (Object each : values) {
					if (isTooLong()) {
						return;
					}
					this.json.append(separator);
					add(each);
					separator = ",";
				}
				this.json.append(separator.equals("[") ? "[]" : "]");
			}
			else if (value != null && value.getClass().isArray()) {
				this.json.append('[');
				for (int i = 0; i < Array.getLength(value) && !isTooLong(); i++) {
					this.json.append(i == 0 ? "" : ",");
					add(Array.get(value, i));
				}
				this.json.append(']');
			}
			else if (value == null || value instanceof Boolean || value instanceof Integer || value instanceof Long
					|| (value instanceof Double number && Double.isFinite(number))) {
				this.json.append(value);
			}
			else {
				addText(value.toString());
			}
		}

		private void addText(String text) {
			this.json.append('"');
			for (int i = 0; i < text.length() && !isTooLong(); i++) {
				char next = text.charAt(i);
				if (next == '"' || next == '\\') {
					this.json.append('\\').append(next);
				}
				else if (next < ' ' || Character.isSurrogate(next)) {
					this.json.append("\\u").append(Integer.toHexString(0x10000 | next), 1, 5);
				}
				else {
					this.json.append(next);
				}
			}
			this.json.append('"');
		}

	}

}
