package com.coderoyale.gamification.service;

import java.time.Instant;
import java.util.UUID;

import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.gamification.domain.XpTransaction;
import com.coderoyale.gamification.repository.XpTransactionRepository;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.domain.Standing;
import com.coderoyale.user.service.StatisticsService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** XP shows learning and effort. It never goes down. */
@Service
public class XpService {

	private final XpTransactionRepository transactions;

	private final StatisticsService statistics;

	XpService(XpTransactionRepository transactions, StatisticsService statistics) {
		this.transactions = transactions;
		this.statistics = statistics;
	}

	/** Has to be saved together with the result of the battle. The database refuses a second reward. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void rewardBattle(Long userId, UUID battleId, Difficulty difficulty, Outcome outcome, Standing standing,
			Instant now) {
		int amount = BattleXp.of(difficulty, outcome, standing);
		if (amount > 0) {
			this.transactions.save(new XpTransaction(userId, amount, XpSource.BATTLE, battleId.toString(), now));
			this.statistics.addXp(userId, amount);
		}
	}

	/** What a player has earned with a battle. */
	@Transactional(readOnly = true)
	public int findBattleXp(Long userId, UUID battleId) {
		return this.transactions
			.findByUserIdAndSourceTypeAndSourceId(userId, XpSource.BATTLE, battleId.toString())
			.map(XpTransaction::getAmount)
			.orElse(0);
	}

}
