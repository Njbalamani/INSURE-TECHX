package com.insuretechx.audit.repository;

import com.insuretechx.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("select a from AuditLog a where (:actor is null or lower(a.actor) like lower(concat('%', :actor, '%'))) " +
            "and (:action is null or lower(a.action) like lower(concat('%', :action, '%'))) " +
            "and (:from is null or a.occurredAt >= :from) and (:to is null or a.occurredAt <= :to) " +
            "order by a.occurredAt desc")
    Page<AuditLog> search(@Param("actor") String actor, @Param("action") String action,
                          @Param("from") Instant from, @Param("to") Instant to, Pageable pageable);

    long countByOccurredAtAfter(Instant from);
}
