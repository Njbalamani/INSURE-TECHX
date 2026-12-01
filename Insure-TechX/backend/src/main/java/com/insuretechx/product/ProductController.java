package com.insuretechx.product;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.ProductType;
import com.insuretechx.product.dto.ProductDtos.ActiveRequest;
import com.insuretechx.product.dto.ProductDtos.CoverageRequest;
import com.insuretechx.product.dto.ProductDtos.CoverageResponse;
import com.insuretechx.product.dto.ProductDtos.ProductRequest;
import com.insuretechx.product.dto.ProductDtos.ProductResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@CrossOrigin
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResponse<ProductResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ProductType type,
            @RequestParam(required = false) Boolean active,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(service.search(q, type, active, pageable));
    }

    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<ProductResponse>> catalog() { return ApiResponse.ok(service.catalog()); }

    @GetMapping("/type/{type}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<ProductResponse>> byType(@PathVariable ProductType type) {
        return ApiResponse.ok(service.byType(type));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<ProductResponse> get(@PathVariable Long id) { return ApiResponse.ok(service.get(id)); }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        return ApiResponse.ok("Product created", service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<ProductResponse> update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return ApiResponse.ok("Product updated", service.update(id, request));
    }

    @PostMapping("/{id}/new-version")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<ProductResponse> newVersion(@PathVariable Long id) {
        return ApiResponse.ok("New product version created", service.newVersion(id));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<ProductResponse> active(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return ApiResponse.ok("Product status updated", service.setActive(id, request.active()));
    }

    @PostMapping("/{id}/coverages")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<ProductResponse> addCoverage(@PathVariable Long id, @Valid @RequestBody CoverageRequest request) {
        return ApiResponse.ok("Coverage added", service.addCoverage(id, request));
    }

    @PutMapping("/{id}/coverages/{coverageId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<CoverageResponse> updateCoverage(@PathVariable Long id, @PathVariable Long coverageId,
                                                        @Valid @RequestBody CoverageRequest request) {
        return ApiResponse.ok("Coverage updated", service.updateCoverage(id, coverageId, request));
    }
}
