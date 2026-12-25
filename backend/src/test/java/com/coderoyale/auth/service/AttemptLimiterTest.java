package com.coderoyale.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.coderoyale.TestClock;
import com.coderoyale.common.web.ApiException;

import org.junit.jupiter.api.Test;

class AttemptLimiterTest {

	private static final Duration PERIOD = Duration.ofMinutes(15);

	private final TestClock clock = new TestClock();

	private final AttemptLimiter limiter = new AttemptLimiter(this.clock);

	@Test
	void stopsAfterTheLimitAndSaysHowLongToWait() {
		attempt(3);

		assertThatExceptionOfType(ApiException.class).isThrownBy(() -> attempt(1)).satisfies((ex) -> {
			assertThat(ex.getStatusCode().value()).isEqualTo(429);
			assertThat(ex.getBody().getDetail()).isEqualTo("Too many attempts. Try again in 15 minutes.");
			assertThat(Integer.parseInt(ex.getHeaders().getFirst("Retry-After"))).isBetween(890, 900);
		});
	}

	@Test
	void startsAgainAfterThePeriod() {
		attempt(3);
		this.clock.advance(PERIOD);

		assertThatCode(() -> attempt(3)).doesNotThrowAnyException();
	}

	@Test
	void waitingTimeDoesNotGrowWithMoreAttempts() {
		attempt(3);
		this.clock.advance(PERIOD.minusSeconds(5));
		assertThatExceptionOfType(ApiException.class).isThrownBy(() -> attempt(1));
		this.clock.advance(Duration.ofSeconds(5));

		assertThatCode(() -> attempt(1)).doesNotThrowAnyException();
	}

	@Test
	void successfulAttemptsDoNotCount() {
		for (int i = 0; i < 50; i++) {
			attempt(1);
			this.limiter.takeBack("key");
		}

		assertThatCode(() -> attempt(3)).doesNotThrowAnyException();
	}

	@Test
	void differentKeysAreIndependent() {
		attempt(3);

		assertThatCode(() -> this.limiter.count("other", 3, PERIOD)).doesNotThrowAnyException();
	}

	@Test
	void manyAttemptsAtOnceDoNotSlipThrough() {
		AtomicInteger allowed = new AtomicInteger();
		try (var threads = Executors.newFixedThreadPool(8)) {
			for (int i = 0; i < 200; i++) {
				threads.submit(() -> {
					this.limiter.count("key", 3, PERIOD);
					allowed.incrementAndGet();
				});
			}
		}

		assertThat(allowed).hasValue(3);
	}

	private void attempt(int times) {
		for (int i = 0; i < times; i++) {
			this.limiter.count("key", 3, PERIOD);
		}
	}

}
