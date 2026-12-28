package com.coderoyale.battle.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.service.ComputerPlayer.Move;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.submission.service.Attempt;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** When the computer sends its programs. */
class ComputerPlayerTest {

	private static final Instant START = Instant.parse("2026-12-28T10:00:00Z");

	/** 100 minutes, so every minute is one percent. */
	private static final Instant END = START.plus(Duration.ofMinutes(100));

	private final ComputerPlayer computer = new ComputerPlayer();

	@Test
	void movesAreNeitherTooEarlyNorTooLate() {
		List<Integer> firstTries = new ArrayList<>();
		List<Integer> solutions = new ArrayList<>();
		for (int i = 0; i < 1_000; i++) {
			Battle battle = battle();
			firstTries.add(findMinute(this.computer, battle, Move.FIRST_TRY, List.of()));
			solutions.add(findMinute(this.computer, battle, Move.SOLUTION, List.of(attempt(true, 3))));
		}

		// Spread over the whole time, so that nobody can rely on it
		assertThat(firstTries).allMatch((minute) -> minute >= 8 && minute <= 15).contains(9, 14);
		assertThat(solutions).allMatch((minute) -> minute >= 45 && minute <= 75).contains(47, 73);
	}

	@Test
	void sameBattleHasAlwaysTheSamePlan() {
		Battle battle = battle();
		ComputerPlayer afterRestart = new ComputerPlayer();

		int before = findMinute(this.computer, battle, Move.SOLUTION, List.of(attempt(true, 3)));

		assertThat(findMinute(afterRestart, battle, Move.SOLUTION, List.of(attempt(true, 3)))).isEqualTo(before);
	}

	@Test
	void oneProgramAfterTheOther() {
		Battle battle = battle();

		assertThat(this.computer.findMove(battle, List.of(), END)).contains(Move.FIRST_TRY);
		assertThat(this.computer.findMove(battle, List.of(attempt(false, null)), END)).as("being checked").isEmpty();
		assertThat(this.computer.findMove(battle, List.of(attempt(true, 3)), END)).contains(Move.SOLUTION);
		assertThat(this.computer.findMove(battle, List.of(attempt(true, 3), attempt(true, 10)), END)).as("finished")
			.isEmpty();
	}

	/** Otherwise a short problem with the sandbox would take a program away from the computer. */
	@Test
	void programThatNobodyCouldCheckIsSentAgain() {
		Battle battle = battle();

		assertThat(this.computer.findMove(battle, List.of(attempt(true, null)), END)).contains(Move.FIRST_TRY);
		assertThat(this.computer.findMove(battle, List.of(attempt(true, 3), attempt(true, null)), END))
			.contains(Move.SOLUTION);
	}

	@Test
	void knowsOnlyItsOwnQuestions() {
		assertThat(this.computer.knows("power-pair")).isTrue();
		assertThat(this.computer.knows("test-echo")).isFalse();
		assertThat(this.computer.getProgram("power-pair", Move.FIRST_TRY)).contains("findPair")
			.isNotEqualTo(this.computer.getProgram("power-pair", Move.SOLUTION));
	}

	/** The first full minute in which the computer makes this move. */
	private static int findMinute(ComputerPlayer computer, Battle battle, Move move, List<Attempt> sent) {
		for (int minute = 0; minute <= 100; minute++) {
			Instant now = START.plus(Duration.ofMinutes(minute));
			if (computer.findMove(battle, sent, now).filter(move::equals).isPresent()) {
				return minute;
			}
		}
		return -1;
	}

	private static Battle battle() {
		Battle battle = Battle.againstComputer(Difficulty.EASY, START, START);
		ReflectionTestUtils.setField(battle, "id", UUID.randomUUID());
		battle.startCountdown(1L, START, END);
		return battle;
	}

	private static Attempt attempt(boolean checked, Integer testsPassed) {
		return new Attempt(1L, START, checked, testsPassed);
	}

}
