package com.insuretechx.risk.dto;

import com.insuretechx.common.enums.RiskCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;

public final class RiskDtos {

    private RiskDtos() { }

    public record RiskContext(
            @NotBlank String entityType,
            @NotNull Long entityId,
            int claimCount12m,
            boolean duplicateClaimIndicator,
            BigDecimal claimAmount,
            BigDecimal policySumInsured,
            int customerAge,
            int missingDocuments,
            int daysToExpiry,
            int priorRejections,
            boolean manualReviewFlag
    ) { }

    public record RiskRuleRequest(@NotBlank String code, @NotBlank String name, String appliesTo,
                                  @NotBlank String conditionType, BigDecimal threshold,
                                  @Min(0) @Max(100) int points, boolean enabled, String description) { }

    public record RiskRuleResponse(Long id, String code, String name, String appliesTo, String conditionType,
                                   BigDecimal threshold, int points, boolean enabled, String description) { }

    public record RiskAssessmentResponse(Long id, String entityType, Long entityId, int score,
                                         RiskCategory category, String factors, String explanation,
                                         String recommendation, String assessedBy, Instant createdAt) { }
}
