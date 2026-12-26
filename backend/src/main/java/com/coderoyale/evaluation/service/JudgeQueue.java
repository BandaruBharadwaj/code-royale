package com.coderoyale.evaluation.service;

import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import com.coderoyale.common.web.ApiException;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * The line in front of the sandbox. Everyone can have one program in it, so a single person cannot
 * keep the others waiting. Battles go first, because their time is running.
 */
@Component
public class JudgeQueue {

	private static final Logger logger = LoggerFactory.getLogger(JudgeQueue.class);

	private static final int LENGTH = 50;

	/** The first one is the most urgent. */
	public enum Urgency {

		BATTLE, PRACTICE, BACKGROUND

	}

	private final Set<Long> users = ConcurrentHashMap.newKeySet();

	private final Semaphore places = new Semaphore(LENGTH);

	private final AtomicLong numbers = new AtomicLong();

	private final ExecutorService workers;

	JudgeQueue(SandboxProperties properties) {
		this.workers = new ThreadPoolExecutor(properties.workers(), properties.workers(), 0, TimeUnit.SECONDS,
				new PriorityBlockingQueue<>(), Thread.ofPlatform().name("judge-", 1).factory());
	}

	/**
	 * Reserves a place, so that nothing is saved for a program that cannot be judged. The line is
	 * never full for players in a battle.
	 */
	public Place enter(Long userId, Urgency urgency) {
		if (!this.users.add(userId)) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Your last code is still being checked.")
				.withHeader(HttpHeaders.RETRY_AFTER, "2");
		}
		if (urgency != Urgency.BATTLE && !this.places.tryAcquire()) {
			this.users.remove(userId);
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
					"Many players are checking their code right now. Try again in a moment.")
				.withHeader(HttpHeaders.RETRY_AFTER, "5");
		}
		return new Place(userId, urgency);
	}

	/** Needs no place, so the caller has to limit the number of jobs. */
	public void start(Urgency urgency, Runnable job) {
		add(urgency, () -> {
			try {
				job.run();
			}
			catch (RuntimeException ex) {
				logger.error("A job in the line of the sandbox failed", ex);
			}
			return null;
		});
	}

	private <T> Future<T> add(Urgency urgency, Callable<T> job) {
		var task = new Job<>(urgency, this.numbers.incrementAndGet(), job);
		this.workers.execute(task);
		return task;
	}

	@PreDestroy
	void stop() {
		this.workers.shutdownNow();
	}

	private static final class Job<T> extends FutureTask<T> implements Comparable<Job<?>> {

		private final Urgency urgency;

		private final long number;

		private Job(Urgency urgency, long number, Callable<T> job) {
			super(job);
			this.urgency = urgency;
			this.number = number;
		}

		@Override
		public int compareTo(Job<?> other) {
			int byUrgency = this.urgency.compareTo(other.urgency);
			return (byUrgency != 0) ? byUrgency : Long.compare(this.number, other.number);
		}

	}

	/** Has to be used or left. */
	public final class Place {

		private final Long userId;

		private final Urgency urgency;

		private final AtomicBoolean left = new AtomicBoolean();

		private Place(Long userId, Urgency urgency) {
			this.userId = userId;
			this.urgency = urgency;
		}

		/** Runs the job when it is this place's turn, and leaves the queue afterwards. */
		public <T> Future<T> start(Callable<T> job) {
			return add(this.urgency, () -> {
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
				if (this.urgency != Urgency.BATTLE) {
					JudgeQueue.this.places.release();
				}
			}
		}

	}

}
