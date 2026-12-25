package com.coderoyale.matchmaking.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.question.domain.Difficulty;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * The players who wait for a random opponent. They are in Redis, and only the script
 * {@code redis/waiting-line.lua} changes them. If Redis loses everything, players search again and
 * nothing else is lost.
 */
@Component
class WaitingLine {

	private static final Logger logger = LoggerFactory.getLogger(WaitingLine.class);

	@SuppressWarnings("rawtypes")
	private static final RedisScript<List> SCRIPT = RedisScript.of(new ClassPathResource("redis/waiting-line.lua"),
			List.class);

	private final StringRedisTemplate redis;

	private final Clock clock;

	WaitingLine(StringRedisTemplate redis, Clock clock) {
		this.redis = redis;
		this.clock = clock;
	}

	/** Joining again for the same difficulty keeps the place in the line. */
	void join(Long userId, Difficulty difficulty, int rating) {
		run("join", userId, difficulty.name(), String.valueOf(rating));
	}

	/**
	 * Looks for an opponent and takes both players out of the line in one step. Players who do not
	 * ask for 10 seconds lose their place, because they have closed the page.
	 */
	Search search(Long userId) {
		List<String> answer = run("search", userId);
		return switch (answer.getFirst()) {
			case "WAITING" -> new Waiting(Difficulty.valueOf(answer.get(1)),
					Instant.ofEpochMilli(Long.parseLong(answer.get(2))), Integer.parseInt(answer.get(3)),
					Integer.parseInt(answer.get(4)));
			case "MATCHED" -> new Matched(Difficulty.valueOf(answer.get(1)), Long.valueOf(answer.get(2)));
			case "PAIRING" -> new Pairing();
			default -> new Gone();
		};
	}

	/** The battle for this player exists now. */
	void paired(Long userId) {
		tryToRun("paired", userId);
	}

	/** Puts a player back who was matched and has no battle now. The time waited before still counts. */
	void comeBack(Long userId) {
		tryToRun("come-back", userId);
	}

	/** Never fails, because lobbies must work without Redis too. */
	void leave(Long userId) {
		tryToRun("leave", userId);
	}

	private void tryToRun(String action, Long userId) {
		try {
			run(action, userId);
		}
		catch (ApiException ex) {
			// Without Redis nobody is matched, and the place in the line ends by itself
			logger.warn("The waiting line missed: {}", action);
		}
	}

	@SuppressWarnings("unchecked")
	private List<String> run(String action, Long userId, String... more) {
		Object[] arguments = new Object[3 + more.length];
		arguments[0] = action;
		arguments[1] = userId.toString();
		arguments[2] = String.valueOf(this.clock.millis());
		System.arraycopy(more, 0, arguments, 3, more.length);
		try {
			return this.redis.execute(SCRIPT, List.of(), arguments);
		}
		catch (DataAccessException ex) {
			logger.warn("Redis does not answer: {}", ex.getMessage());
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
					"Random matches are not available at the moment. You can still challenge a friend.");
		}
	}

	/** What a search can find. */
	sealed interface Search {

	}

	/** @param range how far the rating of an opponent may differ at the moment */
	record Waiting(Difficulty difficulty, Instant since, int rating, int range) implements Search {

	}

	/** Both players are out of the line now and need a battle. */
	record Matched(Difficulty difficulty, Long opponent) implements Search {

	}

	/** Another request has just matched this player and is creating the battle. */
	record Pairing() implements Search {

	}

	/** Not in the line. */
	record Gone() implements Search {

	}

}
