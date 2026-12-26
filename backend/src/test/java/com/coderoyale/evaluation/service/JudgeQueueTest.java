package com.coderoyale.evaluation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.evaluation.service.JudgeQueue.Place;
import com.coderoyale.evaluation.service.JudgeQueue.Urgency;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class JudgeQueueTest {

	private final JudgeQueue queue = new JudgeQueue(
			new SandboxProperties(URI.create("http://127.0.0.1"), "token", 1022, 2));

	@AfterEach
	void stop() {
		this.queue.stop();
	}

	@Test
	void fullQueueRefusesNewPrograms() {
		List<Place> places = new ArrayList<>();
		for (long user = 1; user <= 50; user++) {
			places.add(this.queue.enter(user, Urgency.PRACTICE));
		}

		assertThatExceptionOfType(ApiException.class).isThrownBy(() -> this.queue.enter(51L, Urgency.PRACTICE))
			.satisfies((ex) -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
		places.getFirst().leave();
		this.queue.enter(51L, Urgency.PRACTICE);
	}

	@Test
	void leavingTwiceFreesOnlyOnePlace() {
		for (long user = 2; user <= 50; user++) {
			this.queue.enter(user, Urgency.PRACTICE);
		}
		Place place = this.queue.enter(1L, Urgency.PRACTICE);
		place.leave();
		place.leave();

		this.queue.enter(51L, Urgency.PRACTICE);
		assertThatExceptionOfType(ApiException.class).isThrownBy(() -> this.queue.enter(52L, Urgency.PRACTICE));
	}

	@Test
	void onlyTwoProgramsRunAtTheSameTime() throws InterruptedException {
		var running = new AtomicInteger();
		var most = new AtomicInteger();
		var finished = new CountDownLatch(8);
		for (long user = 1; user <= 8; user++) {
			this.queue.enter(user, Urgency.PRACTICE).start(() -> {
				most.accumulateAndGet(running.incrementAndGet(), Math::max);
				Thread.sleep(30);
				running.decrementAndGet();
				finished.countDown();
				return null;
			});
		}

		assertThat(finished.await(10, TimeUnit.SECONDS)).isTrue();
		assertThat(most).hasValue(2);
	}

}
