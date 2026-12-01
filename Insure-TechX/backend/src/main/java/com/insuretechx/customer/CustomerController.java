package com.insuretechx.customer;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.CustomerStatus;
import com.insuretechx.customer.dto.CustomerDtos.AssignmentRequest;
import com.insuretechx.customer.dto.CustomerDtos.CustomerRequest;
import com.insuretechx.customer.dto.CustomerDtos.CustomerResponse;
import com.insuretechx.customer.dto.CustomerDtos.StatusRequest;
import com.insuretechx.customer.dto.CustomerDtos.VerificationRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
@CrossOrigin
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER','AUDITOR')")
    public ApiResponse<PageResponse<CustomerResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) CustomerStatus status,
            @RequestParam(required = false) String city,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(service.search(q, status, city, pageable));
    }

    @GetMapping("/pending-verification")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','AUDITOR')")
    public ApiResponse<List<CustomerResponse>> pendingVerification() {
        return ApiResponse.ok(service.pendingVerification());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER','AUDITOR')")
    public ApiResponse<CustomerResponse> get(@PathVariable Long id) { return ApiResponse.ok(service.get(id)); }

    @GetMapping("/number/{number}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER','AUDITOR')")
    public ApiResponse<CustomerResponse> getByNumber(@PathVariable String number) {
        return ApiResponse.ok(service.getByNumber(number));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT')")
    public ApiResponse<CustomerResponse> create(@Valid @RequestBody CustomerRequest request) {
        return ApiResponse.ok("Customer created", service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT')")
    public ApiResponse<CustomerResponse> update(@PathVariable Long id, @Valid @RequestBody CustomerRequest request) {
        return ApiResponse.ok("Customer updated", service.update(id, request));
    }

    @PatchMapping("/{id}/verify")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')")
    public ApiResponse<CustomerResponse> verify(@PathVariable Long id, @Valid @RequestBody VerificationRequest request) {
        return ApiResponse.ok("Verification updated", service.verify(id, request.verificationStatus(), request.notes()));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER')")
    public ApiResponse<CustomerResponse> changeStatus(@PathVariable Long id,
                                                      @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok("Status updated", service.changeStatus(id, request.status()));
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER')")
    public ApiResponse<CustomerResponse> assign(@PathVariable Long id,
                                                @Valid @RequestBody AssignmentRequest request) {
        return ApiResponse.ok("Agent assigned", service.assignAgent(id, request.agentUserId(), request.branch()));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ApiResponse<CustomerResponse> me() { return ApiResponse.ok(service.me()); }
}
