package com.insuretechx.product;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.ProductType;
import com.insuretechx.product.dto.ProductDtos.CoverageRequest;
import com.insuretechx.product.dto.ProductDtos.CoverageResponse;
import com.insuretechx.product.dto.ProductDtos.ProductRequest;
import com.insuretechx.product.dto.ProductDtos.ProductResponse;
import com.insuretechx.product.entity.Coverage;
import com.insuretechx.product.entity.InsuranceProduct;
import com.insuretechx.product.repository.ProductRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Service
@Transactional
public class ProductService {

    public static final String DEFAULT_PREMIUM_RULES = """
            {
              "pricingModel": "simulation-v1",
              "ageFactors": [{"min":0,"max":18,"factor":0.90},{"min":19,"max":35,"factor":1.00},
                             {"min":36,"max":55,"factor":1.15},{"min":56,"max":200,"factor":1.35}],
              "sumInsuredLoadingPer100000": 0.50,
              "defaultDiscountPercent": 0,
              "defaultTaxPercent": 0,
              "note": "Demonstration configuration only; not an insurer quotation."
            }
            """;

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) { this.repository = repository; }

    @Audited(action = "PRODUCT_CREATED", entityType = "InsuranceProduct")
    public ProductResponse create(ProductRequest request) {
        if (repository.findByCodeAndProductVersion(request.code(), 1).isPresent()) {
            throw ApiException.conflict("Product code already exists: " + request.code());
        }
        InsuranceProduct product = new InsuranceProduct();
        apply(request, product);
        product.setProductVersion(1);
        product.setActive(request.effectiveFrom() == null || !request.effectiveFrom().isAfter(java.time.LocalDate.now()));
        product.setCreatedBy(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
        return toResponse(repository.save(product));
    }

    @Audited(action = "PRODUCT_UPDATED", entityType = "InsuranceProduct")
    public ProductResponse update(Long id, ProductRequest request) {
        InsuranceProduct product = findEntity(id);
        if (request.code() != null && !product.getCode().equals(request.code())
                && repository.findByCodeAndProductVersion(request.code(), product.getProductVersion()).isPresent()) {
            throw ApiException.conflict("Product code/version already exists: " + request.code());
        }
        apply(request, product);
        return toResponse(repository.save(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) { return toResponse(findEntity(id)); }

    @Transactional(readOnly = true)
    public InsuranceProduct findEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Product not found: " + id));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(String q, ProductType type, Boolean active, Pageable pageable) {
        Page<InsuranceProduct> page = repository.search(q, type, active, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> catalog() {
        return repository.findByActiveTrue().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> byType(ProductType type) {
        return repository.findByTypeAndActiveTrue(type).stream().map(this::toResponse).toList();
    }

    @Audited(action = "PRODUCT_VERSION_CREATED", entityType = "InsuranceProduct")
    public ProductResponse newVersion(Long id) {
        InsuranceProduct source = findEntity(id);
        int next = repository.findAll().stream()
                .filter(p -> p.getCode().equals(source.getCode()))
                .mapToInt(InsuranceProduct::getProductVersion).max().orElse(0) + 1;
        InsuranceProduct copy = new InsuranceProduct();
        copy.setCode(source.getCode());
        copy.setName(source.getName());
        copy.setType(source.getType());
        copy.setCategory(source.getCategory());
        copy.setDescription(source.getDescription());
        copy.setProductVersion(next);
        copy.setActive(false);
        copy.setBasePremium(source.getBasePremium());
        copy.setSumInsuredMin(source.getSumInsuredMin());
        copy.setSumInsuredMax(source.getSumInsuredMax());
        copy.setDefaultTermMonths(source.getDefaultTermMonths());
        copy.setPremiumRules(source.getPremiumRules());
        copy.setEligibilityRules(source.getEligibilityRules());
        copy.setExclusions(new LinkedHashSet<>(source.getExclusions()));
        copy.setEffectiveFrom(java.time.LocalDate.now());
        copy.setCreatedBy(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
        for (Coverage c : source.getCoverages()) {
            Coverage clone = new Coverage();
            clone.setCode(c.getCode());
            clone.setName(c.getName());
            clone.setDescription(c.getDescription());
            clone.setSumInsured(c.getSumInsured());
            clone.setRatePercent(c.getRatePercent());
            clone.setMandatory(c.isMandatory());
            clone.setAddOn(c.isAddOn());
            clone.setActive(c.isActive());
            copy.getCoverages().add(clone);
        }
        source.setActive(false);
        repository.save(source);
        return toResponse(repository.save(copy));
    }

    @Audited(action = "PRODUCT_ACTIVATION_CHANGED", entityType = "InsuranceProduct")
    public ProductResponse setActive(Long id, boolean active) {
        InsuranceProduct product = findEntity(id);
        if (active) {
            repository.findByCode(product.getCode()).stream()
                    .filter(p -> p.isActive() && !p.getId().equals(id))
                    .forEach(p -> { p.setActive(false); repository.save(p); });
        }
        product.setActive(active);
        return toResponse(repository.save(product));
    }

    public ProductResponse findByCodeAndVersion(String code, int version) {
        return repository.findByCodeAndProductVersion(code, version)
                .map(this::toResponse)
                .orElseThrow(() -> ApiException.notFound("Product version not found"));
    }

    @Audited(action = "COVERAGE_ADDED", entityType = "Coverage")
    public ProductResponse addCoverage(Long productId, CoverageRequest request) {
        InsuranceProduct product = findEntity(productId);
        boolean exists = product.getCoverages().stream().anyMatch(c -> c.getCode().equalsIgnoreCase(request.code()));
        if (exists) throw ApiException.conflict("Coverage code already exists: " + request.code());
        Coverage coverage = new Coverage();
        applyCoverage(request, coverage);
        product.getCoverages().add(coverage);
        return toResponse(repository.save(product));
    }

    @Audited(action = "COVERAGE_UPDATED", entityType = "Coverage")
    public CoverageResponse updateCoverage(Long productId, Long coverageId, CoverageRequest request) {
        InsuranceProduct product = findEntity(productId);
        Coverage coverage = product.getCoverages().stream()
                .filter(c -> c.getId().equals(coverageId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Coverage not found"));
        applyCoverage(request, coverage);
        repository.save(product);
        return toCoverage(coverage);
    }

    private void apply(ProductRequest request, InsuranceProduct product) {
        product.setCode(request.code());
        product.setName(request.name());
        product.setType(request.type());
        product.setCategory(request.category());
        product.setDescription(request.description());
        product.setBasePremium(request.basePremium() == null ? BigDecimal.ZERO : request.basePremium());
        product.setSumInsuredMin(request.sumInsuredMin() == null ? BigDecimal.ZERO : request.sumInsuredMin());
        product.setSumInsuredMax(request.sumInsuredMax() == null ? BigDecimal.ZERO : request.sumInsuredMax());
        product.setDefaultTermMonths(request.defaultTermMonths() == null ? 12 : request.defaultTermMonths());
        product.setPremiumRules(request.premiumRules() == null || request.premiumRules().isBlank()
                ? DEFAULT_PREMIUM_RULES : request.premiumRules());
        product.setEligibilityRules(request.eligibilityRules());
        if (request.exclusions() != null) product.setExclusions(new LinkedHashSet<>(request.exclusions()));
        product.setEffectiveFrom(request.effectiveFrom());
        product.setEffectiveTo(request.effectiveTo());
    }

    private void applyCoverage(CoverageRequest request, Coverage coverage) {
        coverage.setCode(request.code());
        coverage.setName(request.name());
        coverage.setDescription(request.description());
        coverage.setSumInsured(request.sumInsured() == null ? BigDecimal.ZERO : request.sumInsured());
        coverage.setRatePercent(request.ratePercent() == null ? BigDecimal.ZERO : request.ratePercent());
        coverage.setMandatory(request.mandatory());
        coverage.setAddOn(request.addOn());
        coverage.setActive(request.active());
    }

    private ProductResponse toResponse(InsuranceProduct p) {
        List<CoverageResponse> coverages = new ArrayList<>();
        for (Coverage c : p.getCoverages()) coverages.add(toCoverage(c));
        return new ProductResponse(p.getId(), p.getCode(), p.getName(), p.getType(), p.getCategory(),
                p.getDescription(), p.getProductVersion(), p.isActive(), p.getBasePremium(), p.getSumInsuredMin(),
                p.getSumInsuredMax(), p.getDefaultTermMonths(), p.getPremiumRules(), p.getEligibilityRules(),
                new java.util.LinkedHashSet<>(p.getExclusions()), p.getEffectiveFrom(), p.getEffectiveTo(), coverages);
    }

    private CoverageResponse toCoverage(Coverage c) {
        return new CoverageResponse(c.getId(), c.getCode(), c.getName(), c.getDescription(), c.getSumInsured(),
                c.getRatePercent(), c.isMandatory(), c.isAddOn(), c.isActive());
    }
}
