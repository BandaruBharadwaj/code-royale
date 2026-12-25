package com.coderoyale.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.coderoyale.common.web.ApiException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Slows down whoever tries something too often, for example passwords. The counters are in
 * memory, which is enough for one server. They start again at zero when it restarts.
 */
@Component
public class AttemptLimiter {

	private static final Duration CLEAN_UP_EVERY = Duration.ofMinutes(1);

	private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

	private final Clock clock;

	private volatile Instant nextCleanUp = Instant.MIN;

	AttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Counts an attempt before it is made, so many attempts at the same moment cannot slip
	 * through together.
	 */
	public void count(String key, int limit, Duration period) {
		Instant now = this.clock.instant();
		removeExpired(now);
		Attempts counted = this.attempts.compute(key, (ignored, before) -> (before == null || before.isOverAt(now))
				? new Attempts(1, now.plus(period)) : new Attempts(before.number() + 1, before.end()));
		if (counted.number() > limit) {
			long seconds = Math.max(1, Duration.between(now, counted.end()).toSeconds());
			long minutes = Math.ceilDiv(seconds, 60);
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
					"Too many attempts. Try again in " + minutes + (minutes == 1 ? " minute." : " minutes."))
				.withHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
		}
	}

	/** Takes one attempt back, because it was a successful one. */
	public void takeBack(String key) {
		this.attempts.computeIfPresent(key,
				(ignored, before) -> (before.number() <= 1) ? null : new Attempts(before.number() - 1, before.end()));
	}

	public void reset(String key) {
		this.attempts.remove(key);
	}

	private void removeExpired(Instant now) {
		if (now.isAfter(this.nextCleanUp)) {
			this.nextCleanUp = now.plus(CLEAN_UP_EVERY);
			this.attempts.values().removeIf((attempts) -> attempts.isOverAt(now));
		}
	}

	private record Attempts(int number, Instant end) {

		boolean isOverAt(Instant time) {
			return !time.isBefore(this.end);
		}

	}

}
