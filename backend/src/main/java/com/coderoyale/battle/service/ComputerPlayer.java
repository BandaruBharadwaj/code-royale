package com.coderoyale.battle.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Stream;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.submission.service.Attempt;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * Decides what the computer does in a battle. It plays by the same rules as everybody: its programs
 * are judged by the same sandbox, and its first one has a typical mistake.
 *
 * <p>When it sends them depends only on the battle, so nothing has to be saved and a restart of the
 * server changes nothing.
 */
@Component
class ComputerPlayer {

	/** What it sends, one after the other. */
	enum Move {

		FIRST_TRY("first-try.java", 0.08, 0.15), SOLUTION("solution.java", 0.45, 0.75);

		private final String file;

		/** The part of the battle time that is over at the earliest and at the latest moment. */
		private final double earliest;

		private final double latest;

		Move(String file, double earliest, double latest) {
			this.file = file;
			this.earliest = earliest;
			this.latest = latest;
		}

	}

	/** The programs of every question that the computer knows, by the address of the question. */
	private final Map<String, Map<Move, String>> programs = new HashMap<>();

	ComputerPlayer() {
		try {
			for (Move move : Move.values()) {
				for (Resource file : new PathMatchingResourcePatternResolver()
					.getResources("classpath:computer/*/" + move.file)) {
					String[] path = file.getURL().getPath().split("/");
					this.programs.computeIfAbsent(path[path.length - 2], (slug) -> new EnumMap<>(Move.class))
						.put(move, file.getContentAsString(StandardCharsets.UTF_8));
				}
			}
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	boolean knows(String slug) {
		return this.programs.containsKey(slug);
	}

	String getProgram(String slug, Move move) {
		return this.programs.get(slug).get(move);
	}

	/**
	 * What the computer has to do now, or nothing.
	 * @param sent everything that it has sent in this battle
	 */
	Optional<Move> findMove(Battle battle, Collection<Attempt> sent, Instant now) {
		if (!sent.stream().allMatch(Attempt::checked)) {
			return Optional.empty();
		}
		// Like a player, it tries again if the sandbox could not check its code
		long done = sent.stream().filter((attempt) -> attempt.testsPassed() != null).count();
		return Stream.of(Move.values())
			.skip(done)
			.findFirst()
			.filter((move) -> !now.isBefore(findTime(battle, move)));
	}

	private static Instant findTime(Battle battle, Move move) {
		var random = new Random(battle.getId().getLeastSignificantBits() + move.ordinal());
		double share = random.nextDouble(move.earliest, move.latest);
		long battleTime = Duration.between(battle.getStartsAt(), battle.getDeadlineAt()).toMillis();
		return battle.getStartsAt().plusMillis(Math.round(battleTime * share));
	}

}
