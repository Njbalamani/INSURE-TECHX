package com.insuretechx.claims.entity;

import com.insuretechx.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "claim_timeline")
public class ClaimTimeline extends BaseEntity {

    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    @Column(name = "from_status", length = 30)
    private String fromStatus;

    @Column(name = "to_status", length = 30)
    private String toStatus;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(columnDefinition = "text")
    private String details;

    @Column(length = 120)
    private String actor;

    public Long getClaimId() { return claimId; }
    public void setClaimId(Long claimId) { this.claimId = claimId; }
    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public String getActor() { return actor; }
    public void setActor(String actor) { this.actor = actor; }
}
