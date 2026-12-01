package com.insuretechx.premium.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class PremiumDtos {

    private PremiumDtos() { }

    public record QuoteRequest(
            @NotNull Long productId,
            Long customerId,
            List<Long> coverageIds,
            BigDecimal sumInsured,
            Integer termMonths,
            Integer customerAge,
            BigDecimal discountPercent,
            BigDecimal taxPercent,
            BigDecimal riskMultiplier,
            boolean renewal
    ) { }

    public record BreakdownLine(String label, String formula, BigDecimal amount) { }

    public record QuoteResponse(
            String quoteNumber,
            Long productId,
            String productCode,
            BigDecimal sumInsured,
            int termMonths,
            BigDecimal basePremium,
            BigDecimal coveragePremium,
            BigDecimal sumInsuredLoading,
            BigDecimal ageFactor,
            BigDecimal riskMultiplier,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal totalPremium,
            String currency,
            List<BreakdownLine> breakdown,
            String explanation,
            Instant createdAt
    ) { }
}
