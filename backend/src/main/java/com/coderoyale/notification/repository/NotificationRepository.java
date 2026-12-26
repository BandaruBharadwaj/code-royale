package com.coderoyale.notification.repository;

import java.time.Instant;
import java.util.List;

import com.coderoyale.notification.domain.Notification;
import com.coderoyale.notification.domain.NotificationType;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	List<Notification> findByUserIdOrderByIdDesc(Long userId, Limit limit);

	int countByUserIdAndReadAtIsNull(Long userId);

	@Query("""
			select notification.userId from Notification notification
			where notification.type = :type and notification.sourceId = :sourceId""")
	List<Long> findUserIds(NotificationType type, String sourceId);

	@Modifying
	@Query("""
			delete from Notification notification
			where notification.type = :type and notification.sourceId = :sourceId and notification.userId in :userIds""")
	void delete(NotificationType type, String sourceId, List<Long> userIds);

	/** Leaves out rows that somebody else is changing at this moment. There will be another chance. */
	@Modifying
	@NativeQuery("""
			delete from notifications where id in (
				select id from notifications where user_id = :userId and created_at < :before for update skip locked)""")
	void deleteOlder(Long userId, Instant before);

	@Modifying
	@Query("""
			update Notification notification set notification.readAt = :now
			where notification.userId = :userId and notification.id <= :upTo and notification.readAt is null""")
	int markAsRead(Long userId, Long upTo, Instant now);

}
