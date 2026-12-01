package com.insuretechx.analytics;

import com.insuretechx.analytics.dto.AnalyticsDtos.Customer360;
import com.insuretechx.analytics.dto.AnalyticsDtos.DashboardMetrics;
import com.insuretechx.analytics.dto.AnalyticsDtos.MonthlyTrend;
import com.insuretechx.analytics.dto.AnalyticsDtos.ProductPerformance;
import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.enums.Role;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.CrossOrigin;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@CrossOrigin
public class AnalyticsController {

    private final AnalyticsService service;
    private final UserRepository userRepository;

    public AnalyticsController(AnalyticsService service, UserRepository userRepository) {
        this.service = service;
        this.userRepository = userRepository;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER','AUDITOR','CUSTOMER')")
    public ApiResponse<DashboardMetrics> dashboard() {
        if (SecurityUtils.isCustomer()) {
            return ApiResponse.ok(service.customerDashboard(customerId()));
        }
        return ApiResponse.ok(service.dashboard());
    }

    @GetMapping("/customer-dashboard")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ApiResponse<DashboardMetrics> customerDashboard() {
        return ApiResponse.ok(service.customerDashboard(customerId()));
    }

    @GetMapping("/products/performance")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AUDITOR')")
    public ApiResponse<List<ProductPerformance>> products() { return ApiResponse.ok(service.productPerformance()); }

    @GetMapping("/trends")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AUDITOR')")
    public ApiResponse<List<MonthlyTrend>> trends() { return ApiResponse.ok(service.monthlyTrends()); }

    @GetMapping("/customer/{customerId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER','CUSTOMER','AUDITOR')")
    public ApiResponse<Customer360> customer(@PathVariable Long customerId) {
        if (SecurityUtils.isCustomer() && !customerId().equals(customerId)) {
            throw com.insuretechx.common.ApiException.forbidden("Customer can only view own analytics");
        }
        return ApiResponse.ok(service.customer360(customerId));
    }

    private Long customerId() {
        String username = SecurityUtils.currentUsername();
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .filter(java.util.Objects::nonNull)
                .orElseThrow(() -> com.insuretechx.common.ApiException.notFound("Customer profile not found"));
    }
}
