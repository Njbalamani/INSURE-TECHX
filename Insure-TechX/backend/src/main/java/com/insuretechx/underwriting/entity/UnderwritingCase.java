package com.insuretechx.underwriting.entity;

import com.insuretechx.common.BaseEntity;
import com.insuretechx.common.enums.RiskCategory;
import com.insuretechx.common.enums.UnderwritingDecision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "underwriting_cases")
public class UnderwritingCase extends BaseEntity {

    @Column(name = "case_number", nullable = false, unique = true, length = 40)
    private String caseNumber;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "underwriter_id")
    private Long underwriterId;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private UnderwritingDecision decision;

    @Column(name = "decision_reason", columnDefinition = "text")
    private String decisionReason;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "risk_score")
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", length = 20)
    private RiskCategory riskCategory = RiskCategory.LOW;

    @Column(name = "risk_factors", columnDefinition = "text")
    private String riskFactors;

    @Column(name = "documents_verified")
    private boolean documentsVerified;

    @Column(name = "submitted_at")
    private Instant submittedAt = Instant.now();

    @Column(name = "decided_at")
    private Instant decidedAt;

    public String getCaseNumber() { return caseNumber; }
    public void setCaseNumber(String caseNumber) { this.caseNumber = caseNumber; }
    public Long getPolicyId() { return policyId; }
    public void setPolicyId(Long policyId) { this.policyId = policyId; }
    public Long getUnderwriterId() { return underwriterId; }
    public void setUnderwriterId(Long underwriterId) { this.underwriterId = underwriterId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UnderwritingDecision getDecision() { return decision; }
    public void setDecision(UnderwritingDecision decision) { this.decision = decision; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public RiskCategory getRiskCategory() { return riskCategory; }
    public void setRiskCategory(RiskCategory riskCategory) { this.riskCategory = riskCategory; }
    public String getRiskFactors() { return riskFactors; }
    public void setRiskFactors(String riskFactors) { this.riskFactors = riskFactors; }
    public boolean isDocumentsVerified() { return documentsVerified; }
    public void setDocumentsVerified(boolean documentsVerified) { this.documentsVerified = documentsVerified; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
}
