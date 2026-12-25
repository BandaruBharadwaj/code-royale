package com.coderoyale.battle.service;

import java.time.Instant;
import java.util.UUID;

import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.domain.MatchType;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.user.service.PlayerCard;

/**
 * A battle as one of its players sees it. It does not name the question, because nobody may
 * read it before the start.
 *
 * @param inviteCode only for battles against a friend
 * @param expiresAt until when the lobby or the ready check waits
 * @param startsAt empty until both players are ready
 * @param serverTime lets the browser show the right time even if its own clock is wrong
 * @param opponent empty until the friend has joined
 */
public record BattleView(UUID id, MatchType matchType, BattleStatus status, Difficulty difficulty, String inviteCode,
		Instant expiresAt, Instant startsAt, Instant serverTime, Player you, Player opponent) {

	public record Player(String username, String displayName, String avatarKey, int rating, ParticipantState state) {

		static Player of(PlayerCard card, ParticipantState state) {
			return new Player(card.username(), card.displayName(), card.avatarKey(), card.rating(), state);
		}

	}

}
