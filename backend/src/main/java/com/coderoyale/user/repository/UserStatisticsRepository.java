package com.coderoyale.user.repository;

import java.util.Collection;
import java.util.List;

import com.coderoyale.common.Placement;
import com.coderoyale.user.domain.UserStatistics;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserStatisticsRepository extends JpaRepository<UserStatistics, Long> {

	/** Always in the same order, so that two changes cannot wait for each other for ever. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select statistics from UserStatistics statistics where statistics.userId in :userIds order by statistics.userId")
	List<UserStatistics> findAllForChange(Collection<Long> userIds);

	/** The players with the highest rating, and in any case the one who asks. */
	@Query("""
			select new com.coderoyale.common.Placement(ranked.userId, ranked.points, ranked.place) from (
				select statistics.userId as userId, cast(statistics.rating as Long) as points,
					rank() over (order by statistics.rating desc) as place,
					row_number() over (order by statistics.rating desc, statistics.userId) as line
				from UserStatistics statistics
				where statistics.user.status = com.coderoyale.user.domain.UserStatus.ACTIVE
					and statistics.wins + statistics.losses + statistics.draws > 0) ranked
			where ranked.line <= :lines or ranked.userId = :userId order by ranked.line""")
	List<Placement> findBestByRating(int lines, Long userId);

	/** The players with the most XP, and in any case the one who asks. */
	@Query("""
			select new com.coderoyale.common.Placement(ranked.userId, ranked.points, ranked.place) from (
				select statistics.userId as userId, cast(statistics.xpTotal as Long) as points,
					rank() over (order by statistics.xpTotal desc) as place,
					row_number() over (order by statistics.xpTotal desc, statistics.userId) as line
				from UserStatistics statistics
				where statistics.user.status = com.coderoyale.user.domain.UserStatus.ACTIVE
					and statistics.xpTotal > 0) ranked
			where ranked.line <= :lines or ranked.userId = :userId order by ranked.line""")
	List<Placement> findBestByXp(int lines, Long userId);

}
