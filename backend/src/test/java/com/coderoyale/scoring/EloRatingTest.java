package com.coderoyale.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.service.EloRating;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EloRatingTest {

	@ParameterizedTest(name = "{0} against {1}, {2}: {3}")
	@CsvSource({ "1000, 1000, WIN, 16", "1000, 1000, LOSS, -16", "1000, 1000, DRAW, 0", "1084, 1102, WIN, 17",
			"1000, 1400, WIN, 29", "1000, 1400, LOSS, -3", "1000, 1400, DRAW, 13", "1400, 1000, WIN, 3",
			"1400, 1000, LOSS, -29", "1400, 1000, DRAW, -13", "3000, 0, WIN, 0", "0, 3000, WIN, 32" })
	void beatingAStrongerPlayerIsWorthMore(int rating, int opponentRating, Outcome outcome, int change) {
		assertThat(EloRating.change(rating, opponentRating, outcome)).isEqualTo(change);
	}

	@Test
	void onePlayerGainsWhatTheOtherLoses() {
		for (int rating = 600; rating <= 1_400; rating++) {
			for (Outcome outcome : Outcome.values()) {
				assertThat(EloRating.change(rating, 1_000, outcome))
					.isEqualTo(-EloRating.change(1_000, rating, outcome.reverse()));
			}
		}
	}

}
