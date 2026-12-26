package com.coderoyale.user.service;

/** The numbers of a player that rewards can depend on. */
public record Statistics(int rating, int battles, int wins, int xp, int bestStreak) {
}
