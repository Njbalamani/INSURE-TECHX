package com.insuretechx.claims.dto;

import com.insuretechx.common.enums.ClaimStatus;
import com.insuretechx.common.enums.RiskCategory;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ClaimDtos {

    private ClaimDtos() { }

    public record ClaimRequest(@NotNull Long policyId, @NotNull String claimCategory,
                               @NotNull LocalDate incidentDate, String description, String incidentLocation,
                               BigDecimal amountClaimed) { }

    public record ClaimResponse(Long id, String claimNumber, Long policyId, Long customerId, String claimCategory,
                                LocalDate incidentDate, LocalDate reportedDate, String description,
                                String incidentLocation, BigDecimal amountClaimed, BigDecimal amountApproved,
                                ClaimStatus status, Long assignedOfficerId, Long investigatorId,
                                String rejectionReason, BigDecimal settlementAmount, boolean duplicateIndicator,
                                int riskScore, RiskCategory riskCategory, Instant createdAt, Instant closedAt) { }

    public record TimelineResponse(String fromStatus, String toStatus, String action, String details,
                                   String actor, Instant createdAt) { }

    public record AssignRequest(Long officerId, Long investigatorId) { }
    public record DecisionRequest(BigDecimal approvedAmount, String reason) { }
    public record DocumentRequest(String reason) { }
}
