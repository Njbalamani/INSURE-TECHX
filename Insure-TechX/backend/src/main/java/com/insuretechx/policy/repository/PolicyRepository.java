package com.insuretechx.policy.repository;

import com.insuretechx.common.enums.PolicyStatus;
import com.insuretechx.policy.entity.Policy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PolicyRepository extends JpaRepository<Policy, Long> {

    @Query("select p from Policy p where (:customerId is null or p.customerId = :customerId) " +
            "and (:status is null or p.status = :status) and (:productId is null or p.productId = :productId)")
    Page<Policy> search(@Param("customerId") Long customerId, @Param("status") PolicyStatus status,
                        @Param("productId") Long productId, Pageable pageable);

    List<Policy> findByCustomerId(Long customerId);
    List<Policy> findByStatusAndExpiryDateBefore(PolicyStatus status, LocalDate date);
    long countByStatus(PolicyStatus status);

    @Query("select p.status, count(p) from Policy p group by p.status")
    List<Object[]> countByStatus();
}
