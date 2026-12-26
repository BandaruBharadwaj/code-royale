package com.coderoyale.scoring.domain;

/** How a battle ended for one of its players. */
public enum Outcome {

	WIN, DRAW, LOSS;

	/** How the same battle ended for the opponent. */
	public Outcome reverse() {
		return switch (this) {
			case WIN -> LOSS;
			case DRAW -> DRAW;
			case LOSS -> WIN;
		};
	}

}
