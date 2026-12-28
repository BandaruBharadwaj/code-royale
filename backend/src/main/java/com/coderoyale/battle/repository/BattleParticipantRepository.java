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

	List<BattleParticipant> findByBattleIdInOrderById(Collection<UUID> battleIds);

	/** The seats of the computer in all battles that are running. */
	@Query("""
			select player from BattleParticipant player join fetch player.battle battle
			where battle.matchType = com.coderoyale.battle.domain.MatchType.COMPUTER
				and battle.status = com.coderoyale.battle.domain.BattleStatus.IN_PROGRESS and not player.active""")
	List<BattleParticipant> findComputerAtWork();

	/** The last battles that a player has finished, the newest first. */
	@Query("""
			select player from BattleParticipant player join fetch player.battle battle
			where player.userId = :userId and battle.status = com.coderoyale.battle.domain.BattleStatus.COMPLETED
			order by battle.completedAt desc limit :count""")
	List<BattleParticipant> findLastFinished(Long userId, int count);

	@Query("select player.battle from BattleParticipant player where player.userId = :userId and player.active")
	Optional<Battle> findActiveBattle(Long userId);

	@Query("select player.battle.id from BattleParticipant player where player.id = :id")
	Optional<UUID> findBattleId(Long id);

	/** Tells whether a player has this question in a battle that is running right now. */
	@Query("""
			select count(player) > 0 from BattleParticipant player
			where player.userId = :userId and player.active and player.battle.questionId = :questionId
				and player.battle.status = com.coderoyale.battle.domain.BattleStatus.IN_PROGRESS""")
	boolean isPlaying(Long userId, Long questionId);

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
