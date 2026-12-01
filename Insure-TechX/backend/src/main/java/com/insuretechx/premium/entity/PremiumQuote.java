package com.insuretechx.premium.entity;

import com.insuretechx.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "premium_quotes")
public class PremiumQuote extends BaseEntity {

    @Column(nullable = false, unique = true, length = 40)
    private String quoteNumber;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "request_json", columnDefinition = "text")
    private String requestJson;

    @Column(name = "breakdown_json", columnDefinition = "text")
    private String breakdownJson;

    @Column(name = "base_premium", precision = 19, scale = 2)
    private BigDecimal basePremium;

    @Column(name = "total_premium", precision = 19, scale = 2)
    private BigDecimal totalPremium;

    @Column(length = 10)
    private String currency = "USD";

    @Column(name = "created_by", length = 100)
    private String createdBy;

    public String getQuoteNumber() { return quoteNumber; }
    public void setQuoteNumber(String quoteNumber) { this.quoteNumber = quoteNumber; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getPolicyId() { return policyId; }
    public void setPolicyId(Long policyId) { this.policyId = policyId; }
    public String getRequestJson() { return requestJson; }
    public void setRequestJson(String requestJson) { this.requestJson = requestJson; }
    public String getBreakdownJson() { return breakdownJson; }
    public void setBreakdownJson(String breakdownJson) { this.breakdownJson = breakdownJson; }
    public BigDecimal getBasePremium() { return basePremium; }
    public void setBasePremium(BigDecimal basePremium) { this.basePremium = basePremium; }
    public BigDecimal getTotalPremium() { return totalPremium; }
    public void setTotalPremium(BigDecimal totalPremium) { this.totalPremium = totalPremium; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
