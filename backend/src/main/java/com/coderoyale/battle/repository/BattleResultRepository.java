package com.coderoyale.battle.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.battle.domain.BattleResult;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BattleResultRepository extends JpaRepository<BattleResult, Long> {

	Optional<BattleResult> findByBattleId(UUID battleId);

	List<BattleResult> findByBattleIdIn(Collection<UUID> battleIds);

	/** Battles between two players that have changed their ratings. */
	@Query("""
			select count(result) from BattleResult result
				join BattleParticipant player on player.battle = result.battle
				join BattleParticipant opponent on opponent.battle = result.battle
			where player.userId = :userId and opponent.userId = :opponentId
				and player.ratingBefore is not null and result.decidedAt > :since""")
	long countRated(Long userId, Long opponentId, Instant since);

}
