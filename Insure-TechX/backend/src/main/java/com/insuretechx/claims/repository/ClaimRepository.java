package com.insuretechx.claims.repository;

import com.insuretechx.common.enums.ClaimStatus;
import com.insuretechx.claims.entity.Claim;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    @Query("select c from Claim c where (:customerId is null or c.customerId = :customerId) " +
            "and (:status is null or c.status = :status) and (:policyId is null or c.policyId = :policyId) " +
            "and (:category is null or :category = '' or lower(c.claimCategory) = lower(:category))")
    Page<Claim> search(@Param("customerId") Long customerId, @Param("status") ClaimStatus status,
                       @Param("policyId") Long policyId, @Param("category") String category, Pageable pageable);

    List<Claim> findByCustomerId(Long customerId);

    @Query("select c from Claim c where c.customerId = :customerId and lower(c.claimCategory) = lower(:category) " +
            "and c.incidentDate between :from and :to")
    List<Claim> findSimilar(@Param("customerId") Long customerId, @Param("category") String category,
                            @Param("from") LocalDate from, @Param("to") LocalDate to);

    long countByStatus(ClaimStatus status);

    @Query("select c.status, count(c) from Claim c group by c.status")
    List<Object[]> countByStatus();

    @Query("select coalesce(sum(c.amountClaimed), 0) from Claim c")
    java.math.BigDecimal totalClaimed();

    @Query("select coalesce(sum(c.settlementAmount), 0) from Claim c where c.status in ('SETTLED','CLOSED')")
    java.math.BigDecimal totalSettled();
}
