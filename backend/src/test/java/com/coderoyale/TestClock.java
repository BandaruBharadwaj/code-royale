package com.coderoyale;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.springframework.context.annotation.Primary;

/** The real time, until a test moves it forward instead of waiting. */
@Primary
public class TestClock extends Clock {

	private volatile Duration ahead = Duration.ZERO;

	private volatile Duration perLook = Duration.ZERO;

	public synchronized void advance(Duration duration) {
		this.ahead = this.ahead.plus(duration);
	}

	/** From now on, this much time passes whenever somebody looks at the clock. */
	public void advanceWithEveryLook(Duration duration) {
		this.perLook = duration;
	}

	public void reset() {
		this.ahead = Duration.ZERO;
		this.perLook = Duration.ZERO;
	}

	@Override
	public Instant instant() {
		if (!this.perLook.isZero()) {
			advance(this.perLook);
		}
		return Instant.now().plus(this.ahead).truncatedTo(ChronoUnit.MICROS);
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		throw new UnsupportedOperationException();
	}

}
