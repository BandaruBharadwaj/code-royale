package com.coderoyale.user.repository;

import java.util.List;

import com.coderoyale.user.domain.BoughtAvatar;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BoughtAvatarRepository extends JpaRepository<BoughtAvatar, Long> {

	List<BoughtAvatar> findByUserId(Long userId);

	boolean existsByUserIdAndAvatarKey(Long userId, String avatarKey);

}
