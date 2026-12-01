package com.insuretechx.claims;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.ClaimStatus;
import com.insuretechx.claims.dto.ClaimDtos.AssignRequest;
import com.insuretechx.claims.dto.ClaimDtos.ClaimRequest;
import com.insuretechx.claims.dto.ClaimDtos.ClaimResponse;
import com.insuretechx.claims.dto.ClaimDtos.DecisionRequest;
import com.insuretechx.claims.dto.ClaimDtos.DocumentRequest;
import com.insuretechx.claims.dto.ClaimDtos.TimelineResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/claims")
@CrossOrigin
public class ClaimController {

    private final ClaimService service;

    public ClaimController(ClaimService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResponse<ClaimResponse>> search(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) ClaimStatus status,
            @RequestParam(required = false) Long policyId,
            @RequestParam(required = false) String category,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(service.search(customerId, status, policyId, category, pageable));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ApiResponse<List<ClaimResponse>> mine() { return ApiResponse.ok(service.myClaims()); }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<ClaimResponse> get(@PathVariable Long id) { return ApiResponse.ok(service.get(id)); }

    @GetMapping("/{id}/timeline")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','AUDITOR','CUSTOMER')")
    public ApiResponse<List<TimelineResponse>> timeline(@PathVariable Long id) {
        return ApiResponse.ok(service.timeline(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','CUSTOMER')")
    public ApiResponse<ClaimResponse> submit(@Valid @RequestBody ClaimRequest request) {
        return ApiResponse.ok("Claim submitted", service.submit(request));
    }

    @PatchMapping("/{id}/register")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> register(@PathVariable Long id) {
        return ApiResponse.ok("Claim registered", service.register(id));
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER')")
    public ApiResponse<ClaimResponse> assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return ApiResponse.ok("Claim assigned", service.assign(id, request.officerId()));
    }

    @PatchMapping("/{id}/investigate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> investigate(@PathVariable Long id) {
        return ApiResponse.ok("Investigation started", service.startInvestigation(id));
    }

    @PatchMapping("/{id}/request-documents")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> requestDocuments(@PathVariable Long id,
                                                       @Valid @RequestBody DocumentRequest request) {
        return ApiResponse.ok("Documents requested", service.requestDocuments(id, request.reason()));
    }

    @PatchMapping("/{id}/documents-received")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> documentsReceived(@PathVariable Long id) {
        return ApiResponse.ok("Review started", service.documentsReceived(id));
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> review(@PathVariable Long id) {
        return ApiResponse.ok("Review started", service.review(id));
    }

    @PatchMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> approve(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return ApiResponse.ok("Claim approved", service.approve(id, request.approvedAmount(), request.reason()));
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> reject(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return ApiResponse.ok("Claim rejected", service.reject(id, request.reason()));
    }

    @PatchMapping("/{id}/settle")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER')")
    public ApiResponse<ClaimResponse> settle(@PathVariable Long id) {
        return ApiResponse.ok("Claim settled", service.settle(id));
    }

    @PatchMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ClaimResponse> close(@PathVariable Long id) {
        return ApiResponse.ok("Claim closed", service.close(id));
    }
}
