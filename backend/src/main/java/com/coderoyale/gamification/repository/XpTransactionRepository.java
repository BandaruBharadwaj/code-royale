package com.coderoyale.gamification.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.coderoyale.common.Placement;
import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.gamification.domain.XpTransaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface XpTransactionRepository extends JpaRepository<XpTransaction, Long> {

	boolean existsByUserIdAndSourceTypeAndSourceId(Long userId, XpSource sourceType, String sourceId);

	List<XpTransaction> findByUserIdAndEventIdOrderById(Long userId, String eventId);

	List<XpTransaction> findByUserIdAndSourceTypeOrderById(Long userId, XpSource sourceType);

	/** The XP that a player had before this line was added. */
	@Query("""
			select coalesce(sum(transaction.amount), 0) from XpTransaction transaction
			where transaction.userId = :userId and transaction.id < :id""")
	int sumBefore(Long userId, Long id);

	@Query("select min(transaction.createdAt) from XpTransaction transaction")
	Optional<Instant> findFirstTime();

	/**
	 * The players who have earned the most XP in a time, and in any case the one who asks. With
	 * equal XP, whoever got there earlier comes first.
	 */
	@Query("""
			select new com.coderoyale.common.Placement(ranked.userId, ranked.points, ranked.place) from (
				select transaction.userId as userId, sum(transaction.amount) as points,
					rank() over (order by sum(transaction.amount) desc) as place,
					row_number() over (order by sum(transaction.amount) desc, max(transaction.createdAt),
						transaction.userId) as line
				from XpTransaction transaction
				where transaction.createdAt >= :from and transaction.createdAt < :to
					and transaction.userId not in :withoutUserIds
				group by transaction.userId) ranked
			where ranked.line <= :lines or ranked.userId = :userId order by ranked.line""")
	List<Placement> findBest(Instant from, Instant to, Collection<Long> withoutUserIds, int lines, Long userId);

}
