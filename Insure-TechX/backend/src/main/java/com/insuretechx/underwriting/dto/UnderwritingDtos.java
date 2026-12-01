package com.insuretechx.underwriting.dto;

import com.insuretechx.common.enums.RiskCategory;
import com.insuretechx.common.enums.UnderwritingDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public final class UnderwritingDtos {

    private UnderwritingDtos() { }

    public record CaseResponse(Long id, String caseNumber, Long policyId, Long underwriterId, String status,
                               UnderwritingDecision decision, String decisionReason, String notes,
                               int riskScore, RiskCategory riskCategory, String riskFactors,
                               boolean documentsVerified, Instant submittedAt, Instant decidedAt) { }

    public record NoteResponse(Long id, Long caseId, String author, String note, Instant createdAt) { }

    public record AssignRequest(@NotNull Long underwriterId) { }
    public record NoteRequest(@NotBlank String note) { }
    public record VerifyRequest(boolean documentsVerified, String notes) { }
    public record DecisionRequest(@NotNull UnderwritingDecision decision, String reason) { }
}
