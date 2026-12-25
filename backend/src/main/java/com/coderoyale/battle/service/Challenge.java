package com.coderoyale.battle.service;

import java.time.Instant;
import java.util.UUID;

import com.coderoyale.battle.service.BattleView.Player;
import com.coderoyale.question.domain.Difficulty;

/**
 * An invitation from a friend.
 *
 * @param battleId only if you have joined already
 */
public record Challenge(UUID battleId, Difficulty difficulty, Instant expiresAt, Instant serverTime,
		Player challenger) {

}
