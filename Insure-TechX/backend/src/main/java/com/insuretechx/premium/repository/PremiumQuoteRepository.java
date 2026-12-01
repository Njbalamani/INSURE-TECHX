package com.insuretechx.premium.repository;

import com.insuretechx.premium.entity.PremiumQuote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PremiumQuoteRepository extends JpaRepository<PremiumQuote, Long> {
    List<PremiumQuote> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    List<PremiumQuote> findByPolicyIdOrderByCreatedAtDesc(Long policyId);
}
