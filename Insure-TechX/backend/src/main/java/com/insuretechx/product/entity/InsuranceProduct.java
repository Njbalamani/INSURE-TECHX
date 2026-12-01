package com.insuretechx.product.entity;

import com.insuretechx.common.BaseEntity;
import com.insuretechx.common.enums.ProductType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "insurance_products",
        uniqueConstraints = @UniqueConstraint(name = "uk_product_code_version",
                columnNames = {"code", "product_version"}))
public class InsuranceProduct extends BaseEntity {

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 180)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProductType type;

    @Column(length = 80)
    private String category;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "product_version", nullable = false)
    private int productVersion = 1;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "base_premium", nullable = false, precision = 19, scale = 2)
    private BigDecimal basePremium = BigDecimal.ZERO;

    @Column(name = "sum_insured_min", precision = 19, scale = 2)
    private BigDecimal sumInsuredMin = BigDecimal.ZERO;

    @Column(name = "sum_insured_max", precision = 19, scale = 2)
    private BigDecimal sumInsuredMax = BigDecimal.ZERO;

    @Column(name = "default_term_months")
    private int defaultTermMonths = 12;

    @Column(name = "premium_rules", columnDefinition = "text")
    private String premiumRules = "{}";

    @Column(name = "eligibility_rules", columnDefinition = "text")
    private String eligibilityRules;

    @ElementCollection(fetch = FetchType.LAZY)
    @jakarta.persistence.CollectionTable(name = "product_exclusions", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "exclusion", length = 300)
    private Set<String> exclusions = new LinkedHashSet<>();

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private List<Coverage> coverages = new ArrayList<>();

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ProductType getType() { return type; }
    public void setType(ProductType type) { this.type = type; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getProductVersion() { return productVersion; }
    public void setProductVersion(int productVersion) { this.productVersion = productVersion; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public BigDecimal getBasePremium() { return basePremium; }
    public void setBasePremium(BigDecimal basePremium) { this.basePremium = basePremium; }
    public BigDecimal getSumInsuredMin() { return sumInsuredMin; }
    public void setSumInsuredMin(BigDecimal sumInsuredMin) { this.sumInsuredMin = sumInsuredMin; }
    public BigDecimal getSumInsuredMax() { return sumInsuredMax; }
    public void setSumInsuredMax(BigDecimal sumInsuredMax) { this.sumInsuredMax = sumInsuredMax; }
    public int getDefaultTermMonths() { return defaultTermMonths; }
    public void setDefaultTermMonths(int defaultTermMonths) { this.defaultTermMonths = defaultTermMonths; }
    public String getPremiumRules() { return premiumRules; }
    public void setPremiumRules(String premiumRules) { this.premiumRules = premiumRules; }
    public String getEligibilityRules() { return eligibilityRules; }
    public void setEligibilityRules(String eligibilityRules) { this.eligibilityRules = eligibilityRules; }
    public Set<String> getExclusions() { return exclusions; }
    public void setExclusions(Set<String> exclusions) { this.exclusions = exclusions; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public List<Coverage> getCoverages() { return coverages; }
    public void setCoverages(List<Coverage> coverages) { this.coverages = coverages; }
}
