package com.insuretechx.claims.repository;

import com.insuretechx.claims.entity.ClaimTimeline;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ClaimTimelineRepository extends JpaRepository<ClaimTimeline, Long> {
    List<ClaimTimeline> findByClaimIdOrderByCreatedAtDesc(Long claimId);
}
