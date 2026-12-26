package com.coderoyale.gamification.service;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

import com.coderoyale.common.GameDay;
import com.coderoyale.common.Placement;
import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.gamification.domain.XpTransaction;
import com.coderoyale.gamification.repository.XpTransactionRepository;
import com.coderoyale.user.service.StatisticsService;
import com.coderoyale.user.service.UserService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The book of all XP. XP shows learning and effort, so it never goes down. */
@Service
public class XpService {

	/** No player has this id. The database could not compare with an empty list. */
	private static final Long NOBODY = 0L;

	private final XpTransactionRepository transactions;

	private final StatisticsService statistics;

	private final UserService users;

	private final Clock clock;

	XpService(XpTransactionRepository transactions, StatisticsService statistics, UserService users, Clock clock) {
		this.transactions = transactions;
		this.statistics = statistics;
		this.users = users;
		this.clock = clock;
	}

	/**
	 * Returns false if there is nothing to give or the player has had this before. That answer is
	 * only right after {@link StatisticsService#keepForRewards}. Without it, the database would
	 * refuse the second line, and everything else in the transaction would be lost too.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	boolean give(Long userId, XpSource source, String sourceId, int amount, String eventId) {
		if (amount <= 0 || this.transactions.existsByUserIdAndSourceTypeAndSourceId(userId, source, sourceId)) {
			return false;
		}
		this.transactions.save(new XpTransaction(userId, amount, source, sourceId, eventId, this.clock.instant()));
		this.statistics.addXp(userId, amount);
		return true;
	}

	/** When the first XP were earned. Before that, there is no ranking. */
	@Transactional(readOnly = true)
	public YearMonth findFirstMonth() {
		Instant first = this.transactions.findFirstTime().orElseGet(this.clock::instant);
		return YearMonth.from(GameDay.of(first));
	}

	/**
	 * The players who have earned the most XP in this month.
	 * @param lines how many players at most
	 * @param userId is always in the answer, at the end if necessary
	 */
	@Transactional(readOnly = true)
	public List<Placement> findBestOf(YearMonth month, int lines, Long userId) {
		List<Long> withoutUserIds = Stream.concat(Stream.of(NOBODY), this.users.findBlockedIds().stream()).toList();
		return this.transactions.findBest(GameDay.startOf(month.atDay(1)),
				GameDay.startOf(month.plusMonths(1).atDay(1)), withoutUserIds, lines, userId);
	}

}
