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

	@Query("""
			select battle.id from Battle battle
			where battle.status in (com.coderoyale.battle.domain.BattleStatus.LOBBY,
					com.coderoyale.battle.domain.BattleStatus.READY_CHECK) and battle.expiresAt <= :now
				or battle.status = com.coderoyale.battle.domain.BattleStatus.COUNTDOWN and battle.startsAt <= :now""")
	List<UUID> findDue(Instant now);

	boolean existsByQuestionIdAndStatusNot(Long questionId, BattleStatus status);

}
