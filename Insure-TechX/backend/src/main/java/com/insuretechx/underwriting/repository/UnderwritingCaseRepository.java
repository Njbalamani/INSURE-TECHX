package com.insuretechx.underwriting.repository;

import com.insuretechx.underwriting.entity.UnderwritingCase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnderwritingCaseRepository extends JpaRepository<UnderwritingCase, Long> {
    Optional<UnderwritingCase> findByPolicyId(Long policyId);
    List<UnderwritingCase> findByStatus(String status);
}
