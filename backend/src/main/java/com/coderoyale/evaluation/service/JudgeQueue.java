package com.coderoyale.evaluation.service;

import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

import com.coderoyale.common.web.ApiException;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * The line in front of the sandbox. Everyone can have one program in it, so a single person cannot
 * keep the others waiting.
 */
@Component
public class JudgeQueue {

	private static final Logger logger = LoggerFactory.getLogger(JudgeQueue.class);

	private static final int LENGTH = 50;

	private final Set<Long> users = ConcurrentHashMap.newKeySet();

	private final Semaphore places = new Semaphore(LENGTH);

	private final ExecutorService workers;

	JudgeQueue(SandboxProperties properties) {
		this.workers = Executors.newFixedThreadPool(properties.workers(),
				Thread.ofPlatform().name("judge-", 1).factory());
	}

	/** Reserves a place, so that nothing is saved for a program that cannot be judged. */
	public Place enter(Long userId) {
		if (!this.users.add(userId)) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Your last code is still being checked.")
				.withHeader(HttpHeaders.RETRY_AFTER, "2");
		}
		if (!this.places.tryAcquire()) {
			this.users.remove(userId);
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
					"Many players are checking their code right now. Try again in a moment.")
				.withHeader(HttpHeaders.RETRY_AFTER, "5");
		}
		return new Place(userId);
	}

	/** For work that no player is waiting for. */
	public void startInBackground(Runnable job) {
		this.workers.execute(job);
	}

	@PreDestroy
	void stop() {
		this.workers.shutdownNow();
	}

	/** Has to be used or left. */
	public final class Place {

		private final Long userId;

		private final AtomicBoolean left = new AtomicBoolean();

		private Place(Long userId) {
			this.userId = userId;
		}

		/** Runs the job when it is this place's turn, and leaves the queue afterwards. */
		public <T> Future<T> start(Callable<T> job) {
			return JudgeQueue.this.workers.submit(() -> {
				try {
					return job.call();
				}
				finally {
					leave();
				}
			});
		}

		/** For results that the player waits for. */
		public <T> T runAndWait(Callable<T> job) {
			try {
				return start(job).get();
			}
			catch (ExecutionException ex) {
				if (ex.getCause() instanceof SandboxUnavailableException) {
					logger.warn("The sandbox could not run a program", ex.getCause());
					throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
							"The sandbox that runs code is not available. Your code is not the problem. Try again in a minute.");
				}
				throw new IllegalStateException(ex.getCause());
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(ex);
			}
		}

		public void leave() {
			if (this.left.compareAndSet(false, true)) {
				JudgeQueue.this.users.remove(this.userId);
				JudgeQueue.this.places.release();
			}
		}

	}

}
