package com.insuretechx.payment;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.ClaimStatus;
import com.insuretechx.common.enums.NotificationType;
import com.insuretechx.common.enums.PaymentStatus;
import com.insuretechx.claims.entity.Claim;
import com.insuretechx.claims.repository.ClaimRepository;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.notification.NotificationService;
import com.insuretechx.payment.dto.PaymentDtos.PaymentResponse;
import com.insuretechx.payment.dto.PaymentDtos.ReconciliationResponse;
import com.insuretechx.payment.dto.PaymentDtos.RefundRequest;
import com.insuretechx.payment.dto.PaymentDtos.RefundResponse;
import com.insuretechx.payment.dto.PaymentDtos.SettlementResponse;
import com.insuretechx.payment.entity.Payment;
import com.insuretechx.payment.entity.Refund;
import com.insuretechx.payment.entity.Settlement;
import com.insuretechx.payment.PaymentGateway;
import com.insuretechx.payment.repository.PaymentRepository;
import com.insuretechx.payment.repository.RefundRepository;
import com.insuretechx.payment.repository.SettlementRepository;
import com.insuretechx.policy.entity.Policy;
import com.insuretechx.policy.repository.PolicyRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final SettlementRepository settlementRepository;
    private final PolicyRepository policyRepository;
    private final ClaimRepository claimRepository;
    private final PaymentGateway gateway;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public PaymentService(PaymentRepository paymentRepository, RefundRepository refundRepository,
                          SettlementRepository settlementRepository, PolicyRepository policyRepository,
                          ClaimRepository claimRepository, PaymentGateway gateway,
                          NotificationService notificationService, UserRepository userRepository) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.settlementRepository = settlementRepository;
        this.policyRepository = policyRepository;
        this.claimRepository = claimRepository;
        this.gateway = gateway;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    @Audited(action = "PREMIUM_PAYMENT_RECORDED", entityType = "Payment")
    public PaymentResponse recordPremiumPayment(Long policyId, BigDecimal amount, String method, String remarks) {
        Policy policy = policyRepository.findById(policyId)
                .orElseThrow(() -> ApiException.notFound("Policy not found"));
        assertCustomerPolicyAccess(policy);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.badRequest("Payment amount must be positive");
        }
        Payment payment = newPayment("PREMIUM", policyId, null, policy.getCustomerId(), amount, method, remarks);
        complete(payment);
        notificationService.create(NotificationType.PAYMENT_RECEIVED, "Premium payment recorded",
                "Payment " + payment.getPaymentReference() + " for policy " + policy.getPolicyNumber()
                        + " was simulated successfully. No real transfer occurred.",
                null, policy.getCustomerId(), "POLICY", policy.getId());
        return toResponse(payment);
    }

    @Audited(action = "SETTLEMENT_CREATED", entityType = "Settlement")
    public SettlementResponse createSettlement(Long claimId, BigDecimal amount, String notes) {
        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> ApiException.notFound("Claim not found"));
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.badRequest("Settlement amount must be positive");
        }
        if (amount.compareTo(claim.getAmountClaimed()) > 0) {
            throw ApiException.badRequest("Settlement amount cannot exceed claimed amount");
        }
        if (claim.getStatus() == ClaimStatus.APPROVED || claim.getStatus() == ClaimStatus.SETTLED) {
            BigDecimal ceiling = claim.getAmountApproved() == null ? BigDecimal.ZERO : claim.getAmountApproved();
            if (amount.compareTo(ceiling) > 0) {
                throw ApiException.badRequest("Settlement amount cannot exceed approved amount");
            }
        }
        if (!settlementRepository.findByClaimId(claimId).isEmpty()) {
            throw ApiException.conflict("A settlement already exists for this claim");
        }
        Settlement settlement = new Settlement();
        settlement.setSettlementNumber("STL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        settlement.setClaimId(claimId);
        settlement.setAmount(amount);
        settlement.setNotes(notes);
        return toResponse(settlementRepository.save(settlement));
    }

    @Audited(action = "SETTLEMENT_APPROVED", entityType = "Settlement")
    public SettlementResponse approveSettlement(Long id) {
        Settlement settlement = settlementRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Settlement not found"));
        if (!"PENDING_APPROVAL".equals(settlement.getApprovalStatus())) {
            throw ApiException.badRequest("Settlement is not pending approval");
        }
        settlement.setApprovalStatus("APPROVED");
        settlement.setApprovedBy(currentUser());
        settlement.setApprovedAt(Instant.now());
        return toResponse(settlementRepository.save(settlement));
    }

    @Audited(action = "SETTLEMENT_PAID", entityType = "Payment")
    public PaymentResponse paySettlement(Long settlementId) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> ApiException.notFound("Settlement not found"));
        if (!"APPROVED".equals(settlement.getApprovalStatus())) {
            throw ApiException.badRequest("Settlement must be approved before payment");
        }
        if (settlement.getPaymentId() != null) throw ApiException.conflict("Settlement already paid");
        Claim claim = claimRepository.findById(settlement.getClaimId())
                .orElseThrow(() -> ApiException.notFound("Claim not found"));
        Payment payment = newPayment("SETTLEMENT", null, claim.getId(), claim.getCustomerId(),
                settlement.getAmount(), "SANDBOX", "Settlement " + settlement.getSettlementNumber());
        complete(payment);
        settlement.setPaymentId(payment.getId());
        settlementRepository.save(settlement);
        claim.setSettlementAmount(settlement.getAmount());
        claimRepository.save(claim);
        notificationService.create(NotificationType.SETTLEMENT_PAID, "Settlement paid",
                "Settlement " + settlement.getSettlementNumber() + " of " + settlement.getAmount()
                        + " was simulated. No real transfer occurred.",
                null, claim.getCustomerId(), "CLAIM", claim.getId());
        return toResponse(payment);
    }

    @Audited(action = "SETTLEMENT_COMPLETED", entityType = "Settlement")
    public SettlementResponse settleClaim(Long claimId, BigDecimal amount) {
        Settlement settlement = settlementRepository.findByClaimId(claimId).stream().findFirst()
                .orElseGet(() -> createSettlementEntity(claimId, amount));
        SettlementResponse approved = "PENDING_APPROVAL".equals(settlement.getApprovalStatus())
                ? approveSettlement(settlement.getId()) : toResponse(settlement);
        if (settlement.getPaymentId() == null) paySettlement(settlement.getId());
        return approved;
    }

    @Audited(action = "REFUND_RECORDED", entityType = "Refund")
    public RefundResponse refund(Long paymentId, RefundRequest request) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> ApiException.notFound("Payment not found"));
        BigDecimal alreadyRefunded = refundRepository.findByPaymentId(paymentId).stream()
                .map(Refund::getAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (alreadyRefunded.add(request.amount()).compareTo(payment.getAmount()) > 0) {
            throw ApiException.badRequest("Refund cannot exceed the remaining refundable amount");
        }
        Refund refund = new Refund();
        refund.setRefundReference("RFD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        refund.setPaymentId(paymentId);
        refund.setAmount(request.amount());
        refund.setReason(request.reason());
        payment.setStatus(PaymentStatus.REFUNDED);
        paymentRepository.save(payment);
        return toResponse(refundRepository.save(refund));
    }

    @Audited(action = "PAYMENT_RECONCILED", entityType = "Payment")
    public ReconciliationResponse reconcile(List<Long> paymentIds) {
        int count = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (Long id : paymentIds) {
            Payment payment = paymentRepository.findById(id).orElse(null);
            if (payment != null && payment.getReconciledAt() == null) {
                payment.setReconciledAt(Instant.now());
                payment.setStatus(PaymentStatus.RECONCILED);
                paymentRepository.save(payment);
                total = total.add(payment.getAmount());
                count++;
            }
        }
        return new ReconciliationResponse(count, total);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> byCustomer(Long customerId) {
        assertCustomerRecordAccess(customerId);
        return paymentRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> byPolicy(Long policyId) {
        if (SecurityUtils.isCustomer()) {
            Policy policy = policyRepository.findById(policyId)
                    .orElseThrow(() -> ApiException.notFound("Policy not found"));
            assertCustomerPolicyAccess(policy);
        }
        return paymentRepository.findByPolicyIdOrderByCreatedAtDesc(policyId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> byClaim(Long claimId) {
        if (SecurityUtils.isCustomer()) {
            Claim claim = claimRepository.findById(claimId)
                    .orElseThrow(() -> ApiException.notFound("Claim not found"));
            assertCustomerClaimAccess(claim);
        }
        return paymentRepository.findByClaimIdOrderByCreatedAtDesc(claimId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> all() {
        return paymentRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<SettlementResponse> settlements() {
        return settlementRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> refunds() {
        return refundRepository.findAll().stream().map(this::toResponse).toList();
    }

    private Settlement createSettlementEntity(Long claimId, BigDecimal amount) {
        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> ApiException.notFound("Claim not found"));
        Settlement settlement = new Settlement();
        settlement.setSettlementNumber("STL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        settlement.setClaimId(claimId);
        settlement.setAmount(amount == null ? claim.getAmountApproved() : amount);
        return settlementRepository.save(settlement);
    }

    private Payment newPayment(String type, Long policyId, Long claimId, Long customerId,
                               BigDecimal amount, String method, String remarks) {
        Payment payment = new Payment();
        payment.setPaymentReference("PAY-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        payment.setPaymentType(type);
        payment.setPolicyId(policyId);
        payment.setClaimId(claimId);
        payment.setCustomerId(customerId);
        payment.setAmount(amount);
        payment.setMethod(method == null ? "SANDBOX" : method);
        payment.setRemarks(remarks);
        return payment;
    }

    private void complete(Payment payment) {
        var response = gateway.charge(payment.getPaymentReference(), payment.getAmount(), payment.getMethod());
        if (!response.approved()) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setRemarks(response.message());
            paymentRepository.save(payment);
            throw ApiException.badRequest("Payment simulation failed: " + response.message());
        }
        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setProviderReference(response.providerReference());
        payment.setPaidAt(Instant.now());
        paymentRepository.save(payment);
    }

    private String currentUser() {
        return SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername();
    }

    private void assertCustomerPolicyAccess(Policy policy) {
        if (SecurityUtils.isCustomer() && !currentCustomerId().equals(policy.getCustomerId())) {
            throw ApiException.forbidden("Policy does not belong to current customer");
        }
    }

    private void assertCustomerClaimAccess(Claim claim) {
        if (SecurityUtils.isCustomer() && !currentCustomerId().equals(claim.getCustomerId())) {
            throw ApiException.forbidden("Claim does not belong to current customer");
        }
    }

    private void assertCustomerRecordAccess(Long customerId) {
        if (SecurityUtils.isCustomer() && !currentCustomerId().equals(customerId)) {
            throw ApiException.forbidden("Payments do not belong to current customer");
        }
    }

    private Long currentCustomerId() {
        String username = SecurityUtils.currentUsername();
        if (username == null) throw ApiException.forbidden("Authentication required");
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .filter(java.util.Objects::nonNull)
                .orElseThrow(() -> ApiException.notFound("No customer profile linked to this user"));
    }

    private PaymentResponse toResponse(Payment p) {
        return new PaymentResponse(p.getId(), p.getPaymentReference(), p.getPaymentType(), p.getPolicyId(),
                p.getClaimId(), p.getCustomerId(), p.getAmount(), p.getMethod(), p.getStatus(), p.getProvider(),
                p.getProviderReference(), p.getCurrency(), p.getPaidAt(), p.getReconciledAt(), p.getRemarks());
    }

    private RefundResponse toResponse(Refund r) {
        return new RefundResponse(r.getId(), r.getRefundReference(), r.getPaymentId(), r.getAmount(),
                r.getReason(), r.getStatus(), r.getProcessedAt());
    }

    private SettlementResponse toResponse(Settlement s) {
        return new SettlementResponse(s.getId(), s.getSettlementNumber(), s.getClaimId(), s.getAmount(),
                s.getApprovalStatus(), s.getApprovedBy(), s.getApprovedAt(), s.getPaymentId(), s.getNotes());
    }
}
