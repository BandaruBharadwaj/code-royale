package com.coderoyale.battle.service;

import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.repository.BattleRepository;
import com.coderoyale.question.service.QuestionUsage;

import org.springframework.stereotype.Component;

/** A question must not change while two players work on it. */
@Component
class BattleUsage implements QuestionUsage {

	private final BattleRepository battles;

	BattleUsage(BattleRepository battles) {
		this.battles = battles;
	}

	@Override
	public boolean isUsed(Long questionId) {
		return this.battles.existsByQuestionIdAndStatusNot(questionId, BattleStatus.CANCELLED);
	}

}
