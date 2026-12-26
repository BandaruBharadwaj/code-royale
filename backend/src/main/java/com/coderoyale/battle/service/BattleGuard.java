package com.coderoyale.battle.service;

import com.coderoyale.battle.repository.BattleParticipantRepository;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.submission.service.PracticeGuard;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Practice would be a way around the limits of a battle. */
@Component
class BattleGuard implements PracticeGuard {

	private final BattleParticipantRepository participants;

	BattleGuard(BattleParticipantRepository participants) {
		this.participants = participants;
	}

	@Override
	public void requireAllowed(Long userId, Long questionId) {
		if (this.participants.isPlaying(userId, questionId)) {
			throw new ApiException(HttpStatus.CONFLICT,
					"This is the question of your battle. Solve it there, and practise it afterwards.");
		}
	}

}
