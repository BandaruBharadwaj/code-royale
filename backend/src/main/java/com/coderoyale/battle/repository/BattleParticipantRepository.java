package com.coderoyale.battle.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleParticipant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BattleParticipantRepository extends JpaRepository<BattleParticipant, Long> {

	/** The player who came first is first. */
	List<BattleParticipant> findByBattleIdOrderById(UUID battleId);

	@Query("select player.battle from BattleParticipant player where player.userId = :userId and player.active")
	Optional<Battle> findActiveBattle(Long userId);

	/** Questions that one of these players had in a battle, and when that was the last time. */
	@Query("""
			select battle.questionId as questionId, max(battle.startsAt) as lastTime
			from BattleParticipant player join player.battle battle
			where player.userId in :userIds and battle.questionId in :questionIds
				and battle.status <> com.coderoyale.battle.domain.BattleStatus.CANCELLED
			group by battle.questionId""")
	List<PlayedQuestion> findPlayedQuestions(Collection<Long> userIds, Collection<Long> questionIds);

	interface PlayedQuestion {

		Long getQuestionId();

		Instant getLastTime();

	}

}
