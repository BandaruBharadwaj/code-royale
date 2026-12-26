package com.coderoyale.user.repository;

import java.util.Collection;
import java.util.List;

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

}
