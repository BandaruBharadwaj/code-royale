package com.coderoyale.user.service;

import java.util.List;

/** What a player has and can buy. */
public record AvatarShop(int coins, List<Offer> avatars) {

	/** @param price in coins, 0 if it is free for everybody */
	public record Offer(String key, int price, boolean owned) {
	}

}
