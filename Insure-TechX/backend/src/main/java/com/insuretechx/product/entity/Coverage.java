package com.insuretechx.product.entity;

import com.insuretechx.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "product_coverages")
public class Coverage extends BaseEntity {

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "sum_insured", precision = 19, scale = 2)
    private BigDecimal sumInsured = BigDecimal.ZERO;

    @Column(name = "rate_percent", precision = 10, scale = 4)
    private BigDecimal ratePercent = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean mandatory;

    @Column(name = "add_on")
    private boolean addOn;

    @Column(nullable = false)
    private boolean active = true;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getSumInsured() { return sumInsured; }
    public void setSumInsured(BigDecimal sumInsured) { this.sumInsured = sumInsured; }
    public BigDecimal getRatePercent() { return ratePercent; }
    public void setRatePercent(BigDecimal ratePercent) { this.ratePercent = ratePercent; }
    public boolean isMandatory() { return mandatory; }
    public void setMandatory(boolean mandatory) { this.mandatory = mandatory; }
    public boolean isAddOn() { return addOn; }
    public void setAddOn(boolean addOn) { this.addOn = addOn; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
