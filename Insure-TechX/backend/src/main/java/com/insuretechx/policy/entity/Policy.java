package com.insuretechx.policy.entity;

import com.insuretechx.common.BaseEntity;
import com.insuretechx.common.enums.PolicyStatus;
import com.insuretechx.common.enums.RiskCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "policies")
public class Policy extends BaseEntity {

    @Column(nullable = false, unique = true, length = 40)
    private String policyNumber;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_version")
    private int productVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PolicyStatus status = PolicyStatus.DRAFT;

    @Column(name = "application_date")
    private LocalDate applicationDate = LocalDate.now();

    @Column(name = "effective_date")
    private LocalDate effectiveDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "term_months")
    private int termMonths = 12;

    @Column(name = "sum_insured", precision = 19, scale = 2)
    private BigDecimal sumInsured = BigDecimal.ZERO;

    @Column(name = "total_premium", precision = 19, scale = 2)
    private BigDecimal totalPremium = BigDecimal.ZERO;

    @Column(name = "quote_number", length = 40)
    private String quoteNumber;

    @Column(name = "agent_id")
    private Long agentId;

    @Column(name = "underwriter_id")
    private Long underwriterId;

    @Column(name = "cancellation_reason", columnDefinition = "text")
    private String cancellationReason;

    @Column(name = "renewal_of_id")
    private Long renewalOfId;

    @Column(columnDefinition = "text")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", length = 20)
    private RiskCategory riskCategory = RiskCategory.LOW;

    @Column(name = "risk_score")
    private int riskScore;

    public String getPolicyNumber() { return policyNumber; }
    public void setPolicyNumber(String policyNumber) { this.policyNumber = policyNumber; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public int getProductVersion() { return productVersion; }
    public void setProductVersion(int productVersion) { this.productVersion = productVersion; }
    public PolicyStatus getStatus() { return status; }
    public void setStatus(PolicyStatus status) { this.status = status; }
    public LocalDate getApplicationDate() { return applicationDate; }
    public void setApplicationDate(LocalDate applicationDate) { this.applicationDate = applicationDate; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public int getTermMonths() { return termMonths; }
    public void setTermMonths(int termMonths) { this.termMonths = termMonths; }
    public BigDecimal getSumInsured() { return sumInsured; }
    public void setSumInsured(BigDecimal sumInsured) { this.sumInsured = sumInsured; }
    public BigDecimal getTotalPremium() { return totalPremium; }
    public void setTotalPremium(BigDecimal totalPremium) { this.totalPremium = totalPremium; }
    public String getQuoteNumber() { return quoteNumber; }
    public void setQuoteNumber(String quoteNumber) { this.quoteNumber = quoteNumber; }
    public Long getAgentId() { return agentId; }
    public void setAgentId(Long agentId) { this.agentId = agentId; }
    public Long getUnderwriterId() { return underwriterId; }
    public void setUnderwriterId(Long underwriterId) { this.underwriterId = underwriterId; }
    public String getCancellationReason() { return cancellationReason; }
    public void setCancellationReason(String cancellationReason) { this.cancellationReason = cancellationReason; }
    public Long getRenewalOfId() { return renewalOfId; }
    public void setRenewalOfId(Long renewalOfId) { this.renewalOfId = renewalOfId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public RiskCategory getRiskCategory() { return riskCategory; }
    public void setRiskCategory(RiskCategory riskCategory) { this.riskCategory = riskCategory; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
}
