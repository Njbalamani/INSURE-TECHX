package com.insuretechx.policy.repository;

import com.insuretechx.policy.entity.PolicyHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PolicyHistoryRepository extends JpaRepository<PolicyHistory, Long> {
    List<PolicyHistory> findByPolicyIdOrderByCreatedAtDesc(Long policyId);
}
