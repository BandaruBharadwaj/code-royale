package com.coderoyale.gamification.repository;

import java.util.Optional;

import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.gamification.domain.XpTransaction;

import org.springframework.data.jpa.repository.JpaRepository;

public interface XpTransactionRepository extends JpaRepository<XpTransaction, Long> {

	Optional<XpTransaction> findByUserIdAndSourceTypeAndSourceId(Long userId, XpSource sourceType, String sourceId);

}
