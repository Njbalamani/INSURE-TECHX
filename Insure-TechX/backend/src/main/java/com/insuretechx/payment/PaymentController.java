package com.insuretechx.payment;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.payment.dto.PaymentDtos.PaymentResponse;
import com.insuretechx.payment.dto.PaymentDtos.PremiumPaymentRequest;
import com.insuretechx.payment.dto.PaymentDtos.ReconcileRequest;
import com.insuretechx.payment.dto.PaymentDtos.RefundRequest;
import com.insuretechx.payment.dto.PaymentDtos.RefundResponse;
import com.insuretechx.payment.dto.PaymentDtos.ReconciliationResponse;
import com.insuretechx.payment.dto.PaymentDtos.SettlementRequest;
import com.insuretechx.payment.dto.PaymentDtos.SettlementResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','FINANCE_OFFICER','AUDITOR')")
    public ApiResponse<List<PaymentResponse>> all() { return ApiResponse.ok(service.all()); }

    @GetMapping("/customer/{customerId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','FINANCE_OFFICER','CUSTOMER','AUDITOR')")
    public ApiResponse<List<PaymentResponse>> byCustomer(@PathVariable Long customerId) {
        return ApiResponse.ok(service.byCustomer(customerId));
    }

    @GetMapping("/policy/{policyId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','FINANCE_OFFICER','CUSTOMER','AUDITOR')")
    public ApiResponse<List<PaymentResponse>> byPolicy(@PathVariable Long policyId) {
        return ApiResponse.ok(service.byPolicy(policyId));
    }

    @GetMapping("/claim/{claimId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER','FINANCE_OFFICER','CUSTOMER','AUDITOR')")
    public ApiResponse<List<PaymentResponse>> byClaim(@PathVariable Long claimId) {
        return ApiResponse.ok(service.byClaim(claimId));
    }

    @PostMapping("/premium")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','FINANCE_OFFICER','CUSTOMER')")
    public ApiResponse<PaymentResponse> premium(@Valid @RequestBody PremiumPaymentRequest request) {
        return ApiResponse.ok("Premium payment simulated", service.recordPremiumPayment(
                request.policyId(), request.amount(), request.method(), request.remarks()));
    }

    @GetMapping("/settlements")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<List<SettlementResponse>> settlements() { return ApiResponse.ok(service.settlements()); }

    @PostMapping("/settlements")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<SettlementResponse> settlement(@Valid @RequestBody SettlementRequest request) {
        return ApiResponse.ok("Settlement created", service.createSettlement(
                request.claimId(), request.amount(), request.notes()));
    }

    @PatchMapping("/settlements/{id}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER')")
    public ApiResponse<SettlementResponse> approve(@PathVariable Long id) {
        return ApiResponse.ok("Settlement approved", service.approveSettlement(id));
    }

    @PostMapping("/settlements/{id}/pay")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER')")
    public ApiResponse<PaymentResponse> pay(@PathVariable Long id) {
        return ApiResponse.ok("Settlement payment simulated", service.paySettlement(id));
    }

    @GetMapping("/refunds")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER','AUDITOR')")
    public ApiResponse<List<RefundResponse>> refunds() { return ApiResponse.ok(service.refunds()); }

    @PostMapping("/{id}/refund")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER')")
    public ApiResponse<RefundResponse> refund(@PathVariable Long id, @Valid @RequestBody RefundRequest request) {
        return ApiResponse.ok("Refund recorded", service.refund(id, request));
    }

    @PostMapping("/reconcile")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER')")
    public ApiResponse<ReconciliationResponse> reconcile(@Valid @RequestBody ReconcileRequest request) {
        return ApiResponse.ok("Reconciliation complete", service.reconcile(request.paymentIds()));
    }
}
