package com.insuretechx.notification.repository;

import com.insuretechx.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("select n from Notification n where (:recipient is null or n.recipient = :recipient) " +
            "and (:customerId is null or n.customerId = :customerId) order by n.createdAt desc")
    List<Notification> findFor(@Param("recipient") String recipient, @Param("customerId") Long customerId);

    List<Notification> findByStatusAndScheduledAtBefore(String status, Instant time);

    @Query("select count(n) from Notification n where n.readAt is null and n.recipient = :recipient")
    long countUnread(@Param("recipient") String recipient);
}
