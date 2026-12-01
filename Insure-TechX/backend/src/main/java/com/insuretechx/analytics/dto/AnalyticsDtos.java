package com.insuretechx.analytics.dto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

public final class AnalyticsDtos {

    private AnalyticsDtos() { }

    public record DashboardMetrics(
            long totalCustomers,
            long activePolicies,
            long pendingApplications,
            long totalPolicies,
            long totalClaims,
            long claimsUnderInvestigation,
            long approvedClaims,
            long rejectedClaims,
            long settledClaims,
            BigDecimal totalPremiumVolume,
            BigDecimal collectedPremium,
            BigDecimal settlementAmounts,
            BigDecimal totalClaimed,
            double renewalRate,
            double averageClaimsProcessingDays,
            long notificationsUnread,
            Map<String, Long> policyStatusBreakdown,
            Map<String, Long> claimStatusBreakdown,
            Map<String, Long> riskDistribution,
            List<ProductPerformance> productPerformance,
            List<MonthlyTrend> monthlyTrends
    ) { }

    public record ProductPerformance(String productCode, String productName, String productType,
                                     long policies, BigDecimal premiumVolume, long claims,
                                     BigDecimal settledAmount) { }

    public record MonthlyTrend(String month, long policies, long claims, BigDecimal premium) { }

    public record Customer360(Long customerId, String customerNumber, String name, String email,
                              long policies, long activePolicies, long claims, BigDecimal totalPremium,
                              BigDecimal totalClaimed, BigDecimal totalSettled) { }
}
