package com.coderoyale.common;

import java.time.Clock;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * The single source of time for the whole application. Battles depend on exact deadlines,
 * and tests replace this clock with a fixed one instead of really waiting.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class TimeConfiguration {

	@Bean
	Clock clock() {
		// PostgreSQL would round anything more exact. Clock.tick cannot do this: its millis() fails.
		InstantSource microseconds = () -> Instant.now().truncatedTo(ChronoUnit.MICROS);
		return microseconds.withZone(ZoneOffset.UTC);
	}

}
