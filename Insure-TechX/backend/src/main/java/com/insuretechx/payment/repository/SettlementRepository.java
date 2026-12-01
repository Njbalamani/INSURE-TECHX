package com.insuretechx.payment.repository;

import com.insuretechx.payment.entity.Settlement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {
    List<Settlement> findByClaimId(Long claimId);
}
