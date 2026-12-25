package com.coderoyale.evaluation.service;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.databind.JsonNode;

/** Runs code in our own Judge0, see infra/judge0. Everything travels as Base64, which keeps all letters. */
@Component
@EnableConfigurationProperties(SandboxProperties.class)
class Judge0Executor implements CodeExecutor {

	private static final Logger logger = LoggerFactory.getLogger(Judge0Executor.class);

	/** Waiting or sleeping costs no CPU time, so the clock needs its own limit. */
	private static final Duration EXTRA_CLOCK_TIME = Duration.ofSeconds(5);

	/** The highest clock limit that Judge0 allows. It is also what the compiler gets. */
	private static final Duration MAX_CLOCK_TIME = Duration.ofSeconds(20);

	private static final Duration ASK_AGAIN_AFTER = Duration.ofMillis(75);

	private static final int MAX_OUTPUT_KB = 4096;

	/** Judge0's numbers for a result. 1 and 2 mean waiting and running. */
	private static final int RUNNING = 2;

	private static final int TIME_LIMIT = 5;

	private static final int COMPILE_ERROR = 6;

	private static final int INTERNAL_ERROR = 13;

	private final RestClient judge0;

	private final int language;

	Judge0Executor(SandboxProperties properties) {
		var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(2))
			.build());
		requests.setReadTimeout(Duration.ofSeconds(10));
		this.judge0 = RestClient.builder()
			// Judge0 reads a body as empty when the request does not say how long it is
			.requestFactory(new BufferingClientHttpRequestFactory(requests))
			.baseUrl(properties.url().toString())
			.defaultHeader("X-Auth-Token", properties.token())
			// The second header is the permission to delete
			.defaultHeader("X-Auth-User", properties.token())
			.build();
		this.language = properties.language();
	}

	@Override
	public boolean isReady() {
		try {
			this.judge0.get().uri("/languages/{id}", this.language).retrieve().toBodilessEntity();
			return true;
		}
		catch (RestClientException ex) {
			return false;
		}
	}

	@Override
	public Execution execute(Program program) {
		try {
			String token = send(program);
			JsonNode result = waitForResult(token, program.cpuLimit());
			delete(token);
			return toExecution(result);
		}
		catch (RestClientException ex) {
			throw new SandboxUnavailableException("Judge0 did not answer as expected", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new SandboxUnavailableException("The server is stopping", ex);
		}
	}

	private String send(Program program) {
		Duration clockLimit = program.cpuLimit().plus(EXTRA_CLOCK_TIME);
		if (clockLimit.compareTo(MAX_CLOCK_TIME) > 0) {
			clockLimit = MAX_CLOCK_TIME;
		}
		JsonNode answer = this.judge0.post()
			.uri("/submissions?base64_encoded=true")
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("language_id", this.language, "source_code", encode(program.source()), "stdin",
					encode(program.input()), "cpu_time_limit", seconds(program.cpuLimit()), "wall_time_limit",
					seconds(clockLimit), "max_file_size", MAX_OUTPUT_KB))
			.retrieve()
			.body(JsonNode.class);
		return answer.path("token").asString();
	}

	private JsonNode waitForResult(String token, Duration cpuLimit) throws InterruptedException {
		// Compiling, running and some time for Judge0 itself
		long end = System.nanoTime() + MAX_CLOCK_TIME.multipliedBy(2).plusSeconds(10).toNanos();
		while (System.nanoTime() < end) {
			// Not /submissions/{token}, because Judge0 caches those answers for a second
			JsonNode result = this.judge0.get()
				.uri("/submissions/batch?base64_encoded=true&tokens={token}&fields={fields}", token,
						"status_id,stdout,compile_output,time,memory")
				.retrieve()
				.body(JsonNode.class)
				.path("submissions")
				.path(0);
			int status = result.path("status_id").asInt(INTERNAL_ERROR);
			if (status >= INTERNAL_ERROR) {
				throw new SandboxUnavailableException("Judge0 failed with status " + status, null);
			}
			if (status > RUNNING) {
				return result;
			}
			Thread.sleep(ASK_AGAIN_AFTER);
		}
		throw new SandboxUnavailableException("Judge0 gave no result in time", null);
	}

	/** Judge0 would keep every program and all hidden tests forever. */
	private void delete(String token) {
		try {
			this.judge0.delete().uri("/submissions/{token}?fields=token", token).retrieve().toBodilessEntity();
		}
		catch (RestClientException ex) {
			logger.warn("Judge0 did not delete a finished program", ex);
		}
	}

	private static Execution toExecution(JsonNode result) {
		Outcome outcome = switch (result.path("status_id").asInt()) {
			case COMPILE_ERROR -> Outcome.COMPILE_ERROR;
			case TIME_LIMIT -> Outcome.TIME_LIMIT;
			default -> Outcome.ENDED;
		};
		String output = result.path((outcome == Outcome.COMPILE_ERROR) ? "compile_output" : "stdout").asString("");
		Integer cpuMillis = Optional.of(result.path("time").asString(""))
			.filter((time) -> !time.isEmpty())
			.map((time) -> new BigDecimal(time).movePointRight(3).intValue())
			.orElse(null);
		Integer memoryKb = result.path("memory").isNumber() ? result.path("memory").asInt() : null;
		return new Execution(outcome, decode(output), cpuMillis, memoryKb);
	}

	private static double seconds(Duration duration) {
		return duration.toMillis() / 1000.0;
	}

	private static String encode(String text) {
		return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
	}

	/** Judge0 breaks long Base64 texts into lines. */
	private static String decode(String text) {
		return new String(Base64.getMimeDecoder().decode(text), StandardCharsets.UTF_8);
	}

}
