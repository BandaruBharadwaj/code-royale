package com.coderoyale.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UserStatisticsTest {

	private static final LocalDate MONDAY = LocalDate.of(2026, 12, 28);

	private final UserStatistics asha = new UserStatistics(null);

	@Test
	void nobodyStartsWithAStreak() {
		assertThat(this.asha.getStreakOn(MONDAY)).isZero();
		assertThat(this.asha.getBestStreakDays()).isZero();
	}

	@Test
	void daysInARowAddUpAlsoIntoTheNextYear() {
		for (int i = 0; i < 5; i++) {
			assertThat(this.asha.addSolvedDay(MONDAY.plusDays(i))).isTrue();
			assertThat(this.asha.getStreakOn(MONDAY.plusDays(i))).isEqualTo(i + 1);
		}
		assertThat(this.asha.getBestStreakDays()).isEqualTo(5);
	}

	@Test
	void dayCountsOnlyOnce() {
		this.asha.addSolvedDay(MONDAY);

		assertThat(this.asha.addSolvedDay(MONDAY)).isFalse();
		assertThat(this.asha.getStreakOn(MONDAY)).isOne();
	}

	/** For example a submission from yesterday that the sandbox could only judge today. */
	@Test
	void earlierDayChangesNothing() {
		this.asha.addSolvedDay(MONDAY);

		assertThat(this.asha.addSolvedDay(MONDAY.minusDays(1))).isFalse();
		assertThat(this.asha.getLastSolvedOn()).isEqualTo(MONDAY);
	}

	@Test
	void streakLivesUntilAWholeDayIsMissed() {
		this.asha.addSolvedDay(MONDAY);
		this.asha.addSolvedDay(MONDAY.plusDays(1));

		assertThat(this.asha.getStreakOn(MONDAY.plusDays(2))).as("there is still time today").isEqualTo(2);
		assertThat(this.asha.getStreakOn(MONDAY.plusDays(3))).isZero();
		this.asha.addSolvedDay(MONDAY.plusDays(3));
		assertThat(this.asha.getStreakOn(MONDAY.plusDays(3))).isOne();
		assertThat(this.asha.getBestStreakDays()).as("the record stays").isEqualTo(2);
	}

	@ParameterizedTest(name = "{0} XP are worth {1} coins")
	@CsvSource({ "0, 0", "9, 0", "10, 1", "19, 1", "255, 25" })
	void everyTenXpAreWorthACoin(int xp, int coins) {
		this.asha.addXp(xp);

		assertThat(this.asha.getCoins()).isEqualTo(coins);
	}

	@Test
	void spendingCoinsCostsNoXp() {
		this.asha.addXp(500);

		this.asha.spend(30);

		assertThat(this.asha.getCoins()).isEqualTo(20);
		assertThat(this.asha.getXpTotal()).isEqualTo(500);
	}

}
