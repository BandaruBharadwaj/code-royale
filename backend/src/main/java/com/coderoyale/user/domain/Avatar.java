package com.coderoyale.user.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** The pictures that players can choose from. The website has a drawing for each of them. */
public enum Avatar {

	BOLT(0), CROWN(0), SHIELD(0), FLAME(0), STAR(0), GEM(0),

	GHOST(25), ROCKET(50), PLANET(75), ROBOT(100), CASTLE(150), DRAGON(250);

	private final int price;

	Avatar(int price) {
		this.price = price;
	}

	/** Empty if there is none with this key. */
	public static Optional<Avatar> find(String key) {
		return Arrays.stream(values()).filter((avatar) -> avatar.getKey().equals(key)).findFirst();
	}

	/** The name in the database and on the website. */
	public String getKey() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** In coins. The first ones are free for everybody. */
	public int getPrice() {
		return this.price;
	}

}
