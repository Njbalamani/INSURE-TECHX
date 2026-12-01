package com.insuretechx.policy;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.PolicyStatus;
import com.insuretechx.document.dto.DocumentDtos.DocumentResponse;
import com.insuretechx.policy.dto.PolicyDtos.ApprovalRequest;
import com.insuretechx.policy.dto.PolicyDtos.PolicyHistoryResponse;
import com.insuretechx.policy.dto.PolicyDtos.PolicyRequest;
import com.insuretechx.policy.dto.PolicyDtos.PolicyResponse;
import com.insuretechx.policy.dto.PolicyDtos.ReasonRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/policies")
@CrossOrigin
public class PolicyController {

    private final PolicyService service;

    public PolicyController(PolicyService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResponse<PolicyResponse>> search(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) PolicyStatus status,
            @RequestParam(required = false) Long productId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(service.search(customerId, status, productId, pageable));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ApiResponse<List<PolicyResponse>> mine() { return ApiResponse.ok(service.myPolicies()); }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PolicyResponse> get(@PathVariable Long id) { return ApiResponse.ok(service.get(id)); }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','AUDITOR')")
    public ApiResponse<List<PolicyHistoryResponse>> history(@PathVariable Long id) {
        return ApiResponse.ok(service.history(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','CUSTOMER')")
    public ApiResponse<PolicyResponse> create(@Valid @RequestBody PolicyRequest request) {
        return ApiResponse.ok("Application created", service.create(request));
    }

    @PatchMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','CUSTOMER')")
    public ApiResponse<PolicyResponse> submit(@PathVariable Long id) {
        return ApiResponse.ok("Application submitted", service.submit(id));
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')")
    public ApiResponse<PolicyResponse> review(@PathVariable Long id) {
        return ApiResponse.ok("Review started", service.startReview(id));
    }

    @PatchMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')")
    public ApiResponse<PolicyResponse> approve(@PathVariable Long id,
                                                @Valid @RequestBody(required = false) ApprovalRequest request) {
        return ApiResponse.ok("Policy approved", service.approve(id,
                request == null ? null : request.notes(), request == null ? null : request.underwriterId()));
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')")
    public ApiResponse<PolicyResponse> reject(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        return ApiResponse.ok("Application rejected", service.reject(id, request.reason()));
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CUSTOMER')")
    public ApiResponse<PolicyResponse> cancel(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        return ApiResponse.ok("Policy cancelled", service.cancel(id, request.reason()));
    }

    @PostMapping("/{id}/renew")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','CUSTOMER')")
    public ApiResponse<PolicyResponse> renew(@PathVariable Long id) {
        return ApiResponse.ok("Renewal application created", service.renew(id));
    }

    @PostMapping("/{id}/document")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CUSTOMER')")
    public ApiResponse<DocumentResponse> document(@PathVariable Long id) {
        return ApiResponse.ok("Document generated", service.generateDocument(id));
    }
}
