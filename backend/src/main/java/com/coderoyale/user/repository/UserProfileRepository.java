package com.coderoyale.user.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.coderoyale.user.domain.UserProfile;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

	@Query("select profile from UserProfile profile join fetch profile.user where profile.userId = :userId")
	Optional<UserProfile> findWithUser(Long userId);

	@Query("select profile from UserProfile profile join fetch profile.user where profile.userId in :userIds")
	List<UserProfile> findAllWithUser(Collection<Long> userIds);

	@Query("""
			select profile from UserProfile profile join fetch profile.user user
			where lower(user.username) = lower(:username)""")
	Optional<UserProfile> findByUsername(String username);

}
