package com.coderoyale.user.repository;

import java.util.List;
import java.util.Optional;

import com.coderoyale.user.domain.User;
import com.coderoyale.user.domain.UserStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

	/** Ignores upper and lower case in the same way as the unique index. */
	@Query("select user from User user where lower(user.email) = lower(:email)")
	Optional<User> findByEmail(String email);

	/** Two requests that sign up the same guest wait for each other here. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select user from User user where user.id = :id")
	Optional<User> findForChange(Long id);

	@Query("select user.id from User user where user.kind = com.coderoyale.user.domain.AccountKind.COMPUTER")
	Optional<Long> findIdOfComputer();

	@Query("select user.id from User user where user.status = :status")
	List<Long> findIds(UserStatus status);

}
