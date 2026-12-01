package com.insuretechx.analytics;

import com.insuretechx.analytics.dto.AnalyticsDtos.Customer360;
import com.insuretechx.analytics.dto.AnalyticsDtos.DashboardMetrics;
import com.insuretechx.analytics.dto.AnalyticsDtos.MonthlyTrend;
import com.insuretechx.analytics.dto.AnalyticsDtos.ProductPerformance;
import com.insuretechx.claims.entity.Claim;
import com.insuretechx.claims.repository.ClaimRepository;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.ClaimStatus;
import com.insuretechx.common.enums.PolicyStatus;
import com.insuretechx.common.enums.RiskCategory;
import com.insuretechx.customer.entity.Customer;
import com.insuretechx.customer.repository.CustomerRepository;
import com.insuretechx.notification.repository.NotificationRepository;
import com.insuretechx.payment.repository.PaymentRepository;
import com.insuretechx.policy.entity.Policy;
import com.insuretechx.policy.repository.PolicyRepository;
import com.insuretechx.product.entity.InsuranceProduct;
import com.insuretechx.product.repository.ProductRepository;
import com.insuretechx.risk.repository.RiskAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private final CustomerRepository customerRepository;
    private final PolicyRepository policyRepository;
    private final ClaimRepository claimRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final NotificationRepository notificationRepository;

    public AnalyticsService(CustomerRepository customerRepository, PolicyRepository policyRepository,
                            ClaimRepository claimRepository, PaymentRepository paymentRepository,
                            ProductRepository productRepository, RiskAssessmentRepository riskAssessmentRepository,
                            NotificationRepository notificationRepository) {
        this.customerRepository = customerRepository;
        this.policyRepository = policyRepository;
        this.claimRepository = claimRepository;
        this.paymentRepository = paymentRepository;
        this.productRepository = productRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.notificationRepository = notificationRepository;
    }

    public DashboardMetrics dashboard() {
        List<Policy> policies = policyRepository.findAll();
        List<Claim> claims = claimRepository.findAll();
        Map<String, Long> policyStatus = new LinkedHashMap<>();
        for (Object[] row : policyRepository.countByStatus()) {
            policyStatus.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        Map<String, Long> claimStatus = new LinkedHashMap<>();
        for (Object[] row : claimRepository.countByStatus()) {
            claimStatus.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        Map<String, Long> riskDistribution = new LinkedHashMap<>();
        for (Object[] row : riskAssessmentRepository.countByCategory()) {
            riskDistribution.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        for (RiskCategory category : RiskCategory.values()) riskDistribution.putIfAbsent(category.name(), 0L);

        long renewals = policies.stream().filter(p -> p.getRenewalOfId() != null).count();
        long expired = policies.stream().filter(p -> p.getStatus() == PolicyStatus.EXPIRED).count();
        double renewalRate = (renewals + expired) == 0 ? 0
                : BigDecimal.valueOf(renewals).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(renewals + expired), 2, RoundingMode.HALF_UP).doubleValue();

        List<Claim> completed = claims.stream().filter(c -> c.getClosedAt() != null && c.getCreatedAt() != null).toList();
        double avgDays = completed.isEmpty() ? 0
                : BigDecimal.valueOf(completed.stream()
                        .mapToLong(c -> java.time.temporal.ChronoUnit.DAYS.between(c.getCreatedAt(), c.getClosedAt()))
                        .average().orElse(0))
                        .setScale(2, RoundingMode.HALF_UP).doubleValue();

        BigDecimal premiumVolume = policies.stream().map(Policy::getTotalPremium)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal settlementAmounts = claims.stream().map(Claim::getSettlementAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long unread = notificationRepository.findAll().stream().filter(n -> n.getReadAt() == null).count();

        return new DashboardMetrics(
                customerRepository.count(),
                policyStatus.getOrDefault("ACTIVE", 0L),
                policyStatus.getOrDefault("SUBMITTED", 0L) + policyStatus.getOrDefault("UNDER_REVIEW", 0L),
                policies.size(),
                claims.size(),
                claimStatus.getOrDefault("UNDER_INVESTIGATION", 0L),
                claimStatus.getOrDefault("APPROVED", 0L) + claimStatus.getOrDefault("SETTLED", 0L)
                        + claimStatus.getOrDefault("CLOSED", 0L),
                claimStatus.getOrDefault("REJECTED", 0L),
                claimStatus.getOrDefault("SETTLED", 0L) + claimStatus.getOrDefault("CLOSED", 0L),
                premiumVolume,
                paymentRepository.totalPremiumCollected(),
                settlementAmounts,
                claimRepository.totalClaimed(),
                renewalRate,
                avgDays,
                unread,
                policyStatus,
                claimStatus,
                riskDistribution,
                productPerformance(policies, claims),
                monthlyTrends(policies, claims)
        );
    }

    public DashboardMetrics customerDashboard(Long customerId) {
        List<Policy> policies = policyRepository.findByCustomerId(customerId);
        List<Claim> claims = claimRepository.findByCustomerId(customerId);
        Map<String, Long> policyStatus = new LinkedHashMap<>();
        for (Policy policy : policies) {
            policyStatus.merge(policy.getStatus().name(), 1L, Long::sum);
        }
        Map<String, Long> claimStatus = new LinkedHashMap<>();
        for (Claim claim : claims) {
            claimStatus.merge(claim.getStatus().name(), 1L, Long::sum);
        }
        return new DashboardMetrics(
                1,
                policyStatus.getOrDefault("ACTIVE", 0L),
                policyStatus.getOrDefault("SUBMITTED", 0L) + policyStatus.getOrDefault("UNDER_REVIEW", 0L),
                policies.size(),
                claims.size(),
                claimStatus.getOrDefault("UNDER_INVESTIGATION", 0L),
                claimStatus.getOrDefault("APPROVED", 0L) + claimStatus.getOrDefault("SETTLED", 0L)
                        + claimStatus.getOrDefault("CLOSED", 0L),
                claimStatus.getOrDefault("REJECTED", 0L),
                claimStatus.getOrDefault("SETTLED", 0L) + claimStatus.getOrDefault("CLOSED", 0L),
                policies.stream().map(Policy::getTotalPremium).reduce(BigDecimal.ZERO, BigDecimal::add),
                paymentRepository.totalPremiumCollectedByCustomer(customerId),
                claims.stream().map(Claim::getSettlementAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                claims.stream().map(Claim::getAmountClaimed).reduce(BigDecimal.ZERO, BigDecimal::add),
                0, 0, 0,
                policyStatus, claimStatus, new LinkedHashMap<>(),
                productPerformance(policies, claims), monthlyTrends(policies, claims));
    }

    public List<ProductPerformance> productPerformance() {
        return productPerformance(policyRepository.findAll(), claimRepository.findAll());
    }

    public List<MonthlyTrend> monthlyTrends() {
        return monthlyTrends(policyRepository.findAll(), claimRepository.findAll());
    }

    public Customer360 customer360(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> ApiException.notFound("Customer not found"));
        List<Policy> policies = policyRepository.findByCustomerId(customerId);
        List<Claim> claims = claimRepository.findByCustomerId(customerId);
        return new Customer360(customer.getId(), customer.getCustomerNumber(),
                customer.getFirstName() + " " + customer.getLastName(), customer.getEmail(),
                policies.size(), policies.stream().filter(p -> p.getStatus() == PolicyStatus.ACTIVE).count(),
                claims.size(),
                policies.stream().map(Policy::getTotalPremium).reduce(BigDecimal.ZERO, BigDecimal::add),
                claims.stream().map(Claim::getAmountClaimed).reduce(BigDecimal.ZERO, BigDecimal::add),
                claims.stream().map(Claim::getSettlementAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private List<ProductPerformance> productPerformance(List<Policy> policies, List<Claim> claims) {
        Map<Long, InsuranceProduct> products = productRepository.findAll().stream()
                .collect(Collectors.toMap(InsuranceProduct::getId, p -> p, (a, b) -> a));
        Map<Long, List<Policy>> grouped = policies.stream().collect(Collectors.groupingBy(Policy::getProductId));
        List<ProductPerformance> result = new ArrayList<>();
        for (Map.Entry<Long, List<Policy>> entry : grouped.entrySet()) {
            InsuranceProduct product = products.get(entry.getKey());
            String code = product == null ? "UNKNOWN" : product.getCode();
            String name = product == null ? "Unknown product" : product.getName();
            String type = product == null ? "UNKNOWN" : product.getType().name();
            List<Long> policyIds = entry.getValue().stream().map(Policy::getId).toList();
            long claimCount = claims.stream().filter(c -> policyIds.contains(c.getPolicyId())).count();
            BigDecimal settled = claims.stream().filter(c -> policyIds.contains(c.getPolicyId()))
                    .map(Claim::getSettlementAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal premium = entry.getValue().stream().map(Policy::getTotalPremium)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(new ProductPerformance(code, name, type, entry.getValue().size(), premium, claimCount, settled));
        }
        return result.stream().sorted((a, b) -> Long.compare(b.policies(), a.policies())).toList();
    }

    private List<MonthlyTrend> monthlyTrends(List<Policy> policies, List<Claim> claims) {
        Map<YearMonth, Long> policyCounts = new LinkedHashMap<>();
        Map<YearMonth, Long> claimCounts = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> premiums = new LinkedHashMap<>();
        YearMonth start = YearMonth.now().minusMonths(11);
        for (int i = 0; i < 12; i++) {
            YearMonth month = start.plusMonths(i);
            policyCounts.put(month, 0L);
            claimCounts.put(month, 0L);
            premiums.put(month, BigDecimal.ZERO);
        }
        for (Policy policy : policies) {
            if (policy.getCreatedAt() == null) continue;
            YearMonth month = YearMonth.from(policy.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate());
            if (policyCounts.containsKey(month)) {
                policyCounts.put(month, policyCounts.get(month) + 1);
                premiums.put(month, premiums.get(month).add(policy.getTotalPremium()));
            }
        }
        for (Claim claim : claims) {
            if (claim.getCreatedAt() == null) continue;
            YearMonth month = YearMonth.from(claim.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate());
            if (claimCounts.containsKey(month)) claimCounts.put(month, claimCounts.get(month) + 1);
        }
        List<MonthlyTrend> trends = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            YearMonth month = start.plusMonths(i);
            trends.add(new MonthlyTrend(month.toString(), policyCounts.get(month), claimCounts.get(month),
                    premiums.get(month)));
        }
        return trends;
    }
}
