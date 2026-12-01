package com.insuretechx.product.dto;

import com.insuretechx.common.enums.ProductType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

public final class ProductDtos {

    private ProductDtos() { }

    public record CoverageRequest(@NotBlank String code, @NotBlank String name, String description,
                                  BigDecimal sumInsured, BigDecimal ratePercent,
                                  boolean mandatory, boolean addOn, boolean active) { }

    public record ActiveRequest(@NotNull Boolean active) { }

    public record CoverageResponse(Long id, String code, String name, String description, BigDecimal sumInsured,
                                   BigDecimal ratePercent, boolean mandatory, boolean addOn, boolean active) { }

    public record ProductRequest(@NotBlank String code, @NotBlank String name, @NotNull ProductType type,
                                 String category, String description, BigDecimal basePremium,
                                 BigDecimal sumInsuredMin, BigDecimal sumInsuredMax, Integer defaultTermMonths,
                                 String premiumRules, String eligibilityRules, Set<String> exclusions,
                                 LocalDate effectiveFrom, LocalDate effectiveTo) { }

    public record ProductResponse(Long id, String code, String name, ProductType type, String category,
                                  String description, int version, boolean active, BigDecimal basePremium,
                                  BigDecimal sumInsuredMin, BigDecimal sumInsuredMax, int defaultTermMonths,
                                  String premiumRules, String eligibilityRules, Set<String> exclusions,
                                  LocalDate effectiveFrom, LocalDate effectiveTo,
                                  java.util.List<CoverageResponse> coverages) { }
}
