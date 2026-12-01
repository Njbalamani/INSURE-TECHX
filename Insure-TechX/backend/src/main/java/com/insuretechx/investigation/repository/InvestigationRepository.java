package com.insuretechx.investigation.repository;

import com.insuretechx.investigation.entity.Investigation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvestigationRepository extends JpaRepository<Investigation, Long> {
    Optional<Investigation> findByClaimId(Long claimId);
    List<Investigation> findByStatus(String status);
}
