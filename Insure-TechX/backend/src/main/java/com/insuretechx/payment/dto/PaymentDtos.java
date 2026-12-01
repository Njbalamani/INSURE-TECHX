package com.insuretechx.payment.dto;

import com.insuretechx.common.enums.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class PaymentDtos {

    private PaymentDtos() { }

    public record PremiumPaymentRequest(@NotNull Long policyId,
                                        @NotNull @DecimalMin(value = "0.01", message = "must be positive") BigDecimal amount,
                                        String method, String remarks) { }

    public record SettlementRequest(@NotNull Long claimId,
                                    @NotNull @DecimalMin(value = "0.01", message = "must be positive") BigDecimal amount,
                                    String notes) { }

    public record RefundRequest(@NotNull @DecimalMin(value = "0.01", message = "must be positive") BigDecimal amount,
                                String reason) { }

    public record PaymentResponse(Long id, String paymentReference, String paymentType, Long policyId,
                                  Long claimId, Long customerId, BigDecimal amount, String method,
                                  PaymentStatus status, String provider, String providerReference,
                                  String currency, Instant paidAt, Instant reconciledAt, String remarks) { }

    public record RefundResponse(Long id, String refundReference, Long paymentId, BigDecimal amount,
                                 String reason, String status, Instant processedAt) { }

    public record SettlementResponse(Long id, String settlementNumber, Long claimId, BigDecimal amount,
                                     String approvalStatus, String approvedBy, Instant approvedAt,
                                     Long paymentId, String notes) { }

    public record ReconciliationResponse(int reconciled, BigDecimal totalAmount) { }

    public record ReconcileRequest(
            @NotEmpty @Size(max = 500) List<@NotNull Long> paymentIds
    ) { }
}
