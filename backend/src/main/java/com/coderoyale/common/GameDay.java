package com.coderoyale.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Days and months are the same for all players, wherever they live. So a ranking ends for
 * everybody at the same moment, and nobody gets a longer day by changing a setting.
 */
public final class GameDay {

	private GameDay() {
	}

	public static LocalDate of(Instant time) {
		return LocalDate.ofInstant(time, ZoneOffset.UTC);
	}

	public static Instant startOf(LocalDate day) {
		return day.atStartOfDay().toInstant(ZoneOffset.UTC);
	}

}
