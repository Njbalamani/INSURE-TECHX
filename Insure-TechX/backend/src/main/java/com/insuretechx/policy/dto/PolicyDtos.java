package com.insuretechx.policy.dto;

import com.insuretechx.common.enums.PolicyStatus;
import com.insuretechx.common.enums.RiskCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PolicyDtos {

    private PolicyDtos() { }

    public record PolicyRequest(@NotNull Long productId, Long customerId, BigDecimal sumInsured,
                                Integer termMonths, List<Long> coverageIds, String quoteNumber, String notes) { }

    public record PolicyResponse(Long id, String policyNumber, Long customerId, Long productId,
                                 int productVersion, PolicyStatus status, LocalDate applicationDate,
                                 LocalDate effectiveDate, LocalDate expiryDate, int termMonths,
                                 BigDecimal sumInsured, BigDecimal totalPremium, String quoteNumber,
                                 Long agentId, Long underwriterId, String cancellationReason,
                                 Long renewalOfId, String notes, RiskCategory riskCategory, int riskScore,
                                 Instant createdAt) { }

    public record PolicyHistoryResponse(String fromStatus, String toStatus, String action,
                                        String reason, String actor, Instant createdAt) { }

    public record StatusRequest(PolicyStatus status, String reason) { }

    public record ApprovalRequest(String notes, Long underwriterId) { }

    public record ReasonRequest(@NotBlank String reason) { }
}
