package com.insuretechx.premium;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.premium.dto.PremiumDtos.BreakdownLine;
import com.insuretechx.premium.dto.PremiumDtos.QuoteRequest;
import com.insuretechx.premium.dto.PremiumDtos.QuoteResponse;
import com.insuretechx.premium.entity.PremiumQuote;
import com.insuretechx.premium.repository.PremiumQuoteRepository;
import com.insuretechx.product.entity.Coverage;
import com.insuretechx.product.entity.InsuranceProduct;
import com.insuretechx.product.repository.ProductRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PremiumEngine {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ONE_HUNDRED_THOUSAND = new BigDecimal("100000");

    private final ProductRepository productRepository;
    private final PremiumQuoteRepository quoteRepository;
    private final ObjectMapper objectMapper;
    private final com.insuretechx.identity.repository.UserRepository userRepository;

    public PremiumEngine(ProductRepository productRepository, PremiumQuoteRepository quoteRepository,
                         ObjectMapper objectMapper,
                         com.insuretechx.identity.repository.UserRepository userRepository) {
        this.productRepository = productRepository;
        this.quoteRepository = quoteRepository;
        this.objectMapper = objectMapper;
        this.userRepository = userRepository;
    }

    @Audited(action = "PREMIUM_QUOTED", entityType = "PremiumQuote")
    public QuoteResponse calculate(QuoteRequest request) {
        Long customerId = resolveCustomerId(request.customerId());
        InsuranceProduct product = productRepository.findById(request.productId())
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        int termMonths = request.termMonths() == null ? product.getDefaultTermMonths() : request.termMonths();
        if (termMonths <= 0) throw ApiException.badRequest("Term must be greater than zero");

        BigDecimal sumInsured = request.sumInsured() == null || request.sumInsured().compareTo(BigDecimal.ZERO) <= 0
                ? defaultSumInsured(product) : request.sumInsured();
        if (product.getSumInsuredMax().compareTo(BigDecimal.ZERO) > 0
                && sumInsured.compareTo(product.getSumInsuredMax()) > 0) {
            throw ApiException.badRequest("Sum insured exceeds configured product maximum");
        }

        JsonNode rules = readRules(product.getPremiumRules());
        BigDecimal basePremium = round(product.getBasePremium()
                .multiply(BigDecimal.valueOf(termMonths))
                .divide(BigDecimal.valueOf(Math.max(1, product.getDefaultTermMonths())), 8, RoundingMode.HALF_UP));

        BigDecimal loadingPer100k = decimal(rules.path("sumInsuredLoadingPer100000"), "0.50");
        BigDecimal sumLoading = round(sumInsured.divide(ONE_HUNDRED_THOUSAND, 8, RoundingMode.HALF_UP)
                .multiply(loadingPer100k)
                .multiply(BigDecimal.valueOf(termMonths))
                .divide(BigDecimal.valueOf(12), 8, RoundingMode.HALF_UP));

        BigDecimal coveragePremium = BigDecimal.ZERO;
        List<BreakdownLine> coverageLines = new ArrayList<>();
        List<Coverage> selected = selectedCoverages(product, request.coverageIds());
        for (Coverage coverage : selected) {
            BigDecimal amount = round(coverage.getSumInsured()
                    .multiply(coverage.getRatePercent())
                    .divide(HUNDRED, 8, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(termMonths))
                    .divide(BigDecimal.valueOf(12), 8, RoundingMode.HALF_UP));
            coveragePremium = coveragePremium.add(amount);
            coverageLines.add(new BreakdownLine("Coverage: " + coverage.getName(),
                    "sumInsured x rate% x term/12", amount));
        }
        coveragePremium = round(coveragePremium);

        BigDecimal ageFactor = ageFactor(rules, request.customerAge() == null ? 30 : request.customerAge());
        BigDecimal riskMultiplier = request.riskMultiplier() == null ? BigDecimal.ONE : request.riskMultiplier();
        if (riskMultiplier.compareTo(BigDecimal.ZERO) < 0) throw ApiException.badRequest("Risk multiplier cannot be negative");

        BigDecimal subtotal = round(basePremium.add(sumLoading).add(coveragePremium));
        BigDecimal adjusted = round(subtotal.multiply(ageFactor).multiply(riskMultiplier));
        BigDecimal discountPercent = request.discountPercent() == null
                ? decimal(rules.path("defaultDiscountPercent"), "0") : request.discountPercent();
        BigDecimal discountAmount = round(adjusted.multiply(discountPercent).divide(HUNDRED, 8, RoundingMode.HALF_UP));
        BigDecimal taxable = round(adjusted.subtract(discountAmount));
        BigDecimal taxPercent = request.taxPercent() == null
                ? decimal(rules.path("defaultTaxPercent"), "0") : request.taxPercent();
        BigDecimal taxAmount = round(taxable.multiply(taxPercent).divide(HUNDRED, 8, RoundingMode.HALF_UP));
        BigDecimal total = round(taxable.add(taxAmount));

        List<BreakdownLine> breakdown = new ArrayList<>();
        breakdown.add(new BreakdownLine("Base premium", "product.basePremium x term/defaultTerm", basePremium));
        breakdown.add(new BreakdownLine("Sum insured loading", "sumInsured / 100000 x loadingPer100000 x term/12", sumLoading));
        breakdown.addAll(coverageLines);
        breakdown.add(new BreakdownLine("Age factor x risk multiplier", "subtotal x ageFactor x riskMultiplier",
                adjusted.subtract(subtotal)));
        breakdown.add(new BreakdownLine("Discount", "adjusted x discountPercent/100", discountAmount.negate()));
        breakdown.add(new BreakdownLine("Tax", "(adjusted - discount) x taxPercent/100", taxAmount));

        String explanation = "Simulation calculation. Base premium is prorated by term. Sum-insured loading uses the "
                + "configured per-100,000 rate. Coverage premium is sumInsured x rate% x term/12 for each selected "
                + "coverage. Age and risk multipliers are applied to the subtotal, then discount and tax are applied. "
                + "All amounts use BigDecimal with HALF_UP rounding to 2 decimals. This is not an insurer quotation.";

        PremiumQuote quote = new PremiumQuote();
        quote.setQuoteNumber("PRQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        quote.setProductId(product.getId());
        quote.setCustomerId(customerId);
        quote.setBasePremium(basePremium);
        quote.setTotalPremium(total);
        quote.setCreatedBy(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
        quote.setRequestJson(write(request));
        quote.setBreakdownJson(write(breakdown));
        quoteRepository.save(quote);

        return new QuoteResponse(quote.getQuoteNumber(), product.getId(), product.getCode(), sumInsured, termMonths,
                basePremium, coveragePremium, sumLoading, ageFactor, riskMultiplier, discountAmount, taxAmount,
                total, "USD", breakdown, explanation, quote.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<QuoteResponse> byCustomer(Long customerId) {
        Long effectiveCustomerId = SecurityUtils.isCustomer() ? currentCustomerId() : customerId;
        if (SecurityUtils.isCustomer() && !effectiveCustomerId.equals(customerId)) {
            throw ApiException.forbidden("Quotes do not belong to the current customer");
        }
        return quoteRepository.findByCustomerIdOrderByCreatedAtDesc(effectiveCustomerId).stream()
                .map(this::toResponse).toList();
    }

    private Long resolveCustomerId(Long requested) {
        if (SecurityUtils.isCustomer()) {
            Long own = currentCustomerId();
            if (requested != null && !requested.equals(own)) {
                throw ApiException.forbidden("Customers can only request quotes for their own profile");
            }
            return own;
        }
        return requested;
    }

    private Long currentCustomerId() {
        String username = SecurityUtils.currentUsername();
        if (username == null) throw ApiException.forbidden("Authentication required");
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .filter(java.util.Objects::nonNull)
                .orElseThrow(() -> ApiException.notFound("No customer profile linked to this user"));
    }

    private List<Coverage> selectedCoverages(InsuranceProduct product, List<Long> coverageIds) {
        if (coverageIds == null || coverageIds.isEmpty()) {
            return product.getCoverages().stream().filter(Coverage::isMandatory).filter(Coverage::isActive).toList();
        }
        List<Coverage> selected = product.getCoverages().stream()
                .filter(c -> coverageIds.contains(c.getId()) && c.isActive()).toList();
        if (selected.size() != coverageIds.stream().distinct().count()) {
            throw ApiException.badRequest("One or more selected coverages are invalid for this product");
        }
        return selected;
    }

    private BigDecimal defaultSumInsured(InsuranceProduct product) {
        if (product.getSumInsuredMin().compareTo(BigDecimal.ZERO) > 0) return product.getSumInsuredMin();
        if (product.getSumInsuredMax().compareTo(BigDecimal.ZERO) > 0) return product.getSumInsuredMax();
        return product.getCoverages().stream().map(Coverage::getSumInsured)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private JsonNode readRules(String json) {
        try {
            return json == null || json.isBlank()
                    ? objectMapper.readTree("{}") : objectMapper.readTree(json);
        } catch (Exception ex) {
            throw ApiException.badRequest("Invalid product premium rule configuration");
        }
    }

    private BigDecimal ageFactor(JsonNode rules, int age) {
        JsonNode bands = rules.path("ageFactors");
        if (bands.isArray()) {
            for (JsonNode band : bands) {
                int min = band.path("min").asInt(0);
                int max = band.path("max").asInt(Integer.MAX_VALUE);
                if (age >= min && age <= max) return decimal(band.path("factor"), "1");
            }
        }
        return BigDecimal.ONE;
    }

    private BigDecimal decimal(JsonNode node, String fallback) {
        if (node == null || node.isMissingNode() || node.isNull()) return new BigDecimal(fallback);
        return new BigDecimal(node.asText(fallback));
    }

    private BigDecimal round(BigDecimal value) { return value.setScale(2, RoundingMode.HALF_UP); }

    private String write(Object value) {
        try { return objectMapper.writeValueAsString(value); } catch (Exception ex) { return "{}"; }
    }

    private QuoteResponse toResponse(PremiumQuote q) {
        List<BreakdownLine> lines;
        try {
            lines = objectMapper.readValue(q.getBreakdownJson(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, BreakdownLine.class));
        } catch (Exception ex) { lines = List.of(); }
        return new QuoteResponse(q.getQuoteNumber(), q.getProductId(), "", null, 0, q.getBasePremium(),
                null, null, null, null, null, null, q.getTotalPremium(), q.getCurrency(), lines,
                "Stored deterministic quote. See breakdown.", q.getCreatedAt());
    }
}
