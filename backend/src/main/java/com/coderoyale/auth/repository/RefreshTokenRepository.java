package com.coderoyale.auth.repository;

import java.time.Instant;
import java.util.Optional;

import com.coderoyale.auth.domain.RefreshToken;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	@Modifying
	@Query("update RefreshToken token set token.revokedAt = :now where token.tokenHash = :hash and token.revokedAt is null")
	void revoke(String hash, Instant now);

	@Modifying
	@Query("delete from RefreshToken token where token.userId = :userId and token.expiresAt <= :now")
	void deleteExpired(Long userId, Instant now);

}
