package com.coderoyale.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;

/** The real clock. All other tests use one that they can move. */
class TimeConfigurationTest {

	private final Clock clock = new TimeConfiguration().clock();

	@Test
	void tellsTheTimeAsPostgresCanSaveIt() {
		for (int i = 0; i < 1000; i++) {
			assertThat(this.clock.instant().getNano() % 1000).isZero();
		}
		assertThat(this.clock.instant()).isCloseTo(Instant.now(), within(1, ChronoUnit.SECONDS));
		assertThat(this.clock.getZone()).isEqualTo(ZoneOffset.UTC);
	}

	@Test
	void everyWayToAskForTheTimeWorks() {
		assertThat(Instant.ofEpochMilli(this.clock.millis())).isCloseTo(Instant.now(), within(1, ChronoUnit.SECONDS));
		assertThat(Clock.offset(this.clock, Duration.ofDays(1)).instant()).isAfter(Instant.now());
	}

}
