package com.insuretechx.payment.repository;

import com.insuretechx.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    List<Payment> findByPolicyIdOrderByCreatedAtDesc(Long policyId);
    List<Payment> findByClaimIdOrderByCreatedAtDesc(Long claimId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.paymentType = 'PREMIUM' and p.status = 'COMPLETED'")
    java.math.BigDecimal totalPremiumCollected();

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.customerId = :customerId "
            + "and p.paymentType = 'PREMIUM' and p.status = 'COMPLETED'")
    java.math.BigDecimal totalPremiumCollectedByCustomer(@Param("customerId") Long customerId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.paymentType = 'SETTLEMENT' and p.status = 'COMPLETED'")
    java.math.BigDecimal totalSettlementsPaid();
}
