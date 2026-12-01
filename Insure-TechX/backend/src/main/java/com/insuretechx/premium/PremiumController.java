package com.insuretechx.premium;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.premium.dto.PremiumDtos.QuoteRequest;
import com.insuretechx.premium.dto.PremiumDtos.QuoteResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/premium")
@CrossOrigin
public class PremiumController {

    private final PremiumEngine engine;

    public PremiumController(PremiumEngine engine) { this.engine = engine; }

    @PostMapping("/quote")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CUSTOMER')")
    public ApiResponse<QuoteResponse> quote(@Valid @RequestBody QuoteRequest request) {
        return ApiResponse.ok("Quote calculated", engine.calculate(request));
    }

    @GetMapping("/quotes/customer/{customerId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CUSTOMER','AUDITOR')")
    public ApiResponse<List<QuoteResponse>> byCustomer(@PathVariable Long customerId) {
        return ApiResponse.ok(engine.byCustomer(customerId));
    }
}
