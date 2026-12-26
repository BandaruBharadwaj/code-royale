package com.coderoyale.battle.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BattleRepository extends JpaRepository<Battle, UUID> {

	/** Requests that change the same battle wait for each other here. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select battle from Battle battle where battle.id = :id")
	Optional<Battle> findForChange(UUID id);

	@Query("select battle.id from Battle battle where battle.inviteCode = :inviteCode")
	Optional<UUID> findIdByInviteCode(String inviteCode);

	/** Lobbies and ready checks that nobody has finished in time. */
	@Query("""
			select battle.id from Battle battle
			where battle.status in (com.coderoyale.battle.domain.BattleStatus.LOBBY,
				com.coderoyale.battle.domain.BattleStatus.READY_CHECK) and battle.expiresAt <= :now""")
	List<UUID> findExpired(Instant now);

	/** Battles that have to start or to end. */
	@Query("""
			select battle.id from Battle battle
			where battle.status = com.coderoyale.battle.domain.BattleStatus.COUNTDOWN and battle.startsAt <= :now
				or battle.status = com.coderoyale.battle.domain.BattleStatus.IN_PROGRESS
					and (battle.deadlineAt <= :now or battle.clinchedAt <= :now)
				or battle.status = com.coderoyale.battle.domain.BattleStatus.EVALUATING""")
	List<UUID> findDue(Instant now);

	/** The battle in which the players of an earlier one meet again, if it is not over. */
	@Query("""
			select battle from Battle battle
			where battle.rematchOf = :id
				and battle.status not in (com.coderoyale.battle.domain.BattleStatus.CANCELLED,
					com.coderoyale.battle.domain.BattleStatus.COMPLETED, com.coderoyale.battle.domain.BattleStatus.VOID)
			order by battle.createdAt desc limit 1""")
	Optional<Battle> findRematch(UUID id);

	boolean existsByQuestionIdAndStatusNot(Long questionId, BattleStatus status);

}
